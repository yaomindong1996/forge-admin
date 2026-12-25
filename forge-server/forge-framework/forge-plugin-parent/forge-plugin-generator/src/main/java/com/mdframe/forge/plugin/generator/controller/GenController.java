package com.mdframe.forge.plugin.generator.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mdframe.forge.plugin.generator.domain.entity.GenTable;
import com.mdframe.forge.plugin.generator.domain.entity.GenTableColumn;
import com.mdframe.forge.plugin.generator.dto.*;
import com.mdframe.forge.plugin.generator.service.AiRecommendService;
import com.mdframe.forge.plugin.generator.service.AiSchemaService;
import com.mdframe.forge.plugin.generator.service.IGenTableService;
import com.mdframe.forge.plugin.generator.util.SafeCreateTableSqlValidator;
import com.mdframe.forge.starter.core.annotation.crypto.ApiDecrypt;
import com.mdframe.forge.starter.core.annotation.crypto.ApiEncrypt;
import com.mdframe.forge.starter.core.domain.PageQuery;
import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.core.annotation.log.OperationLog;
import com.mdframe.forge.starter.core.domain.OperationType;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.SessionHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.io.IOException;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

/**
 * 代码生成器Controller
 */
@RestController
@RequestMapping("/generator")
@RequiredArgsConstructor
@Slf4j
@ApiDecrypt
@ApiEncrypt
public class GenController {

    private final IGenTableService genTableService;
    private final AiRecommendService aiRecommendService;
    private final AiSchemaService aiSchemaService;
    private final DataSource dataSource;

    /**
     * 查询数据库表列表
     */
    @GetMapping("/db/list")
    @SaCheckPermission("ai:lowcode:code-preview")
    @OperationLog(module = "代码生成", type = OperationType.QUERY, desc = "查询数据库表列表")
    public RespInfo<List<GenTable>> dbList() {
        List<GenTable> list = genTableService.selectDbTableList();
        return RespInfo.success(list);
    }

    /**
     * 分页查询已导入的表列表
     */
    @GetMapping("/list")
    @SaCheckPermission("ai:lowcode:code-preview")
    @OperationLog(module = "代码生成", type = OperationType.QUERY, desc = "分页查询生成表列表")
    public RespInfo<Page<GenTable>> list(PageQuery pageQuery, String tableName, String tableComment) {
        return RespInfo.success(genTableService.selectGenTablePage(pageQuery, tableName, tableComment));
    }

    /**
     * 根据表ID查询表配置详情
     */
    @GetMapping("/{tableId}")
    @SaCheckPermission("ai:lowcode:code-preview")
    public RespInfo<GenTable> getInfo(@PathVariable Long tableId) {
        GenTable genTable = genTableService.getById(tableId);
        return RespInfo.success(genTable);
    }

    /**
     * 导入表结构（默认数据源）
     */
    @PostMapping("/importTable")
    @SaCheckPermission("ai:lowcode:deploy-ddl")
    @OperationLog(module = "代码生成", type = OperationType.ADD, desc = "导入表结构")
    public RespInfo<Void> importTable(@RequestBody List<String> tableNames) {
        genTableService.importGenTable(tableNames);
        return RespInfo.success();
    }

    /**
     * 导入表结构（指定数据源）
     */
    @PostMapping("/importTable/{datasourceId}")
    @SaCheckPermission("ai:lowcode:deploy-ddl")
    @OperationLog(module = "代码生成", type = OperationType.ADD, desc = "导入表结构")
    public RespInfo<Void> importTableFromDatasource(
            @PathVariable Long datasourceId,
            @RequestBody List<String> tableNames) {
        genTableService.importGenTable(datasourceId, tableNames);
        return RespInfo.success();
    }

    /**
     * 修改表配置
     */
    @PostMapping("/edit")
    @SaCheckPermission("ai:lowcode:deploy-ddl")
    @OperationLog(module = "代码生成", type = OperationType.UPDATE, desc = "修改表配置")
    public RespInfo<Void> edit(@RequestBody GenTable genTable) {
        genTableService.updateGenTable(genTable);
        return RespInfo.success();
    }

    /**
     * 删除表配置
     */
    @PostMapping("/remove")
    @SaCheckPermission("ai:lowcode:deploy-ddl")
    @OperationLog(module = "代码生成", type = OperationType.DELETE, desc = "删除表配置")
    public RespInfo<Void> remove(@RequestBody Long[] tableIds) {
        genTableService.deleteGenTableByIds(tableIds);
        return RespInfo.success();
    }

    /**
     * 预览代码
     */
    @GetMapping("/preview/{tableName}")
    @SaCheckPermission("ai:lowcode:code-preview")
    public RespInfo<Map<String, String>> preview(@PathVariable String tableName) {
        Map<String, String> dataMap = genTableService.previewCode(tableName);
        return RespInfo.success(dataMap);
    }

    /**
     * 生成代码（下载方式）
     */
    @GetMapping("/download/{tableName}")
    @SaCheckPermission("ai:lowcode:code-download")
    public ResponseEntity<byte[]> download(@PathVariable String tableName) throws IOException {
        byte[] data = genTableService.generatorCode(tableName);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + tableName + ".zip")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(data.length)
                .body(data);
    }

    /**
     * 批量生成代码（下载方式）
     */
    @PostMapping("/batchDownload")
    @SaCheckPermission("ai:lowcode:code-download")
    public ResponseEntity<byte[]> batchDownload(@RequestBody String[] tableNames) throws IOException {
        byte[] data = genTableService.batchGeneratorCode(tableNames);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=code.zip")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(data.length)
                .body(data);
    }

    /**
     * 执行建表 SQL（主要用于 AI 生成器直接建表）
     */
    @PostMapping("/executeSql")
    @SaCheckPermission("ai:lowcode:deploy-ddl")
    @OperationLog(module = "代码生成", type = OperationType.ADD, desc = "执行建表SQL")
    public RespInfo<Void> executeSql(@RequestBody GenExecuteSqlDTO body) {
        SessionHelper.assertAdmin("仅超级管理员可以执行建表 SQL");
        String sql = SafeCreateTableSqlValidator.validate(body == null ? null : body.getSql());
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
            log.info("[GenController] 建表成功: {}", sql.substring(0, Math.min(100, sql.length())));
        } catch (Exception e) {
            log.error("[GenController] 执行建表SQL失败", e);
            throw new BusinessException("建表失败: " + e.getMessage());
        }
        return RespInfo.success();
    }

    /**
     * AI 字段推荐
     */
    @PostMapping("/ai/recommendColumns")
    @SaCheckPermission("ai:lowcode:ai-generate")
    public RespInfo<List<GenTableColumn>> recommendColumns(@RequestBody RecommendColumnsRequest request) {
        GenTable table = genTableService.getById(request.getTableId());
        if (table == null) {
            return RespInfo.error("表配置不存在");
        }
        List<GenTableColumn> result = aiRecommendService.recommendColumns(
                request.getTableId(), request.getColumns(), table);
        return RespInfo.success(result);
    }

    /**
     * 自然语言到 Schema 推断
     */
    @PostMapping("/ai/nlToSchema")
    @SaCheckPermission("ai:lowcode:ai-generate")
    public RespInfo<NlToSchemaResult> nlToSchema(@RequestBody NlToSchemaRequest request) {
        NlToSchemaResult result = aiSchemaService.nlToSchema(request.getDescription());
        return RespInfo.success(result);
    }

    /**
     * Schema 追问优化（多轮）
     */
    @PostMapping("/ai/nlToSchemaRefine")
    @SaCheckPermission("ai:lowcode:ai-generate")
    public RespInfo<NlToSchemaResult> nlToSchemaRefine(@RequestBody NlToSchemaRefineRequest request) {
        NlToSchemaResult result = aiSchemaService.nlToSchemaRefine(
                request.getCurrentSchema(), request.getMessage(), request.getSessionId());
        return RespInfo.success(result);
    }

    /**
     * 从 AI Schema 导入为 GenTable 配置
     */
    @PostMapping("/ai/importSchema")
    @SaCheckPermission("ai:lowcode:deploy-ddl")
    @OperationLog(module = "代码生成", type = OperationType.ADD, desc = "AI Schema导入")
    public RespInfo<Void> importSchema(@RequestBody NlToSchemaResult schema) {
        aiSchemaService.importSchema(schema);
        return RespInfo.success();
    }
}
