package com.mdframe.forge.starter.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;
import com.mdframe.forge.starter.flow.entity.FlowModel;
import com.mdframe.forge.starter.flow.dto.FlowStartConfig;
import com.mdframe.forge.starter.flow.dto.FlowModelSortDTO;
import com.mdframe.forge.starter.flow.vo.FlowModelStatisticsVO;
import com.mdframe.forge.starter.flow.vo.FlowModelVersionSummaryVO;

import java.util.List;
import java.util.Map;

/**
 * 流程模型服务接口
 */
public interface FlowModelService extends IService<FlowModel> {

    /**
     * 分页查询流程模型
     */
    IPage<FlowModel> pageFlowModel(Page<FlowModel> page, String modelName, String category, Integer status);

    /**
     * 获取启用的模型列表
     */
    List<FlowModel> getEnabledModels(String category);

    /**
     * 获取当前租户流程模型目录，可按状态过滤；status 为空时包含草稿与已发布模型。
     */
    List<FlowModel> getModels(String category, Integer status);

    /**
     * 获取流程模型状态统计
     */
    FlowModelStatisticsVO getStatusStatistics(String modelName, String category);

    /**
     * 创建流程模型
     */
    FlowModel createModel(FlowModel flowModel);

    /**
     * 恢复软删同 key 模型并写入 BPMN（市场包导入遇 uk 冲突时使用）。
     * 若无软删记录则按普通创建处理。
     */
    FlowModel restoreOrCreateModel(FlowModel flowModel);

    /**
     * 更新流程模型
     */
    FlowModel updateModel(FlowModel flowModel);

    /**
     * 删除流程模型
     */
    void deleteModel(String id);

    /**
     * 部署流程模型
     */
    String deployModel(String id);

    String deployModel(String id, String changeDescription);

    /**
     * 挂起流程模型
     */
    void suspendModel(String id);

    /**
     * 激活流程模型
     */
    void activateModel(String id);

    /**
     * 禁用流程模型
     */
    void disableModel(String id);

    /**
     * 启用流程模型
     */
    void enableModel(String id);

    /**
     * 获取模型详情
     */
    FlowModel getModelDetail(String id);

    /**
     * 根据ModelKey获取模型
     */
    FlowModel getModelByKey(String modelKey);

    /**
     * 按指定租户和 ModelKey 获取未删除模型。启动流程必须用调用方已经解析出的租户，
     * 不能依赖 SessionHelper，避免 TenantContext 与会话租户不一致时读到错误模型。
     */
    FlowModel getModelByKeyAndTenant(String modelKey, Long tenantId);

    /** 获取发起人需要选择的审批节点。 */
    FlowStartConfig getStartConfig(String modelKey);

    /**
     * 获取模型版本历史
     */
    List<FlowModelVersionSummaryVO> getModelVersions(String modelKey);

    /**
     * 导入BPMN模型
     */
    FlowModel importModel(String bpmnXml, String modelName, String category);

    /**
     * 导出BPMN XML
     */
    String exportModel(String id);

    /**
     * 复制模型
     */
    FlowModel copyModel(String id, String newName);

    /**
     * 检查模型Key是否存在
     */
    boolean checkModelKeyExists(String modelKey, String excludeId);

    /** 批量调整当前租户模型目录排序。 */
    void sortModels(FlowModelSortDTO request);
}
