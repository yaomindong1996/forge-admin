package com.mdframe.forge.starter.datascope.handler;

import com.baomidou.mybatisplus.core.toolkit.PluginUtils;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.context.DataScopeContextHolder;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.ParenthesedSelect;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;

import java.sql.SQLException;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 数据权限拦截器 基于 MyBatis Plus InnerInterceptor 实现
 */
@Slf4j
public class DataScopeInterceptor implements InnerInterceptor {

    private static final String DATA_SCOPE_MAPPER_PACKAGE = "com.mdframe.forge.starter.datascope.mapper.";

    private final Supplier<IDataScopeService> dataScopeServiceSupplier;
    private final DataScopeProperties properties;
    private final Set<String> warnedUnconfiguredMappers = ConcurrentHashMap.newKeySet();

    public DataScopeInterceptor(IDataScopeService dataScopeService, DataScopeProperties properties) {
        this(() -> dataScopeService, properties);
    }

    /**
     * 延迟获取数据权限服务，避免 MyBatis-Plus 创建拦截器时提前实例化 Mapper，
     * 形成 Interceptor -> Service -> Mapper -> SqlSessionFactory 的启动循环依赖。
     */
    public DataScopeInterceptor(
            Supplier<IDataScopeService> dataScopeServiceSupplier,
            DataScopeProperties properties) {
        this.dataScopeServiceSupplier = Objects.requireNonNull(
                dataScopeServiceSupplier, "dataScopeServiceSupplier 不能为空");
        this.properties = Objects.requireNonNull(properties, "properties 不能为空");
    }

    @Override
    public void beforeQuery(Executor executor, MappedStatement ms, Object parameter, RowBounds rowBounds,
            ResultHandler resultHandler, BoundSql boundSql) throws SQLException {
        
        // 0. 检查是否跳过数据权限控制（用于后台任务场景）
        if (DataScopeContextHolder.isSkip()) {
            log.debug("数据权限拦截器：已设置跳过标记，跳过权限控制");
            return;
        }

        String mapperId = ms.getId();
        if (mapperId.startsWith(DATA_SCOPE_MAPPER_PACKAGE)) {
            return;
        }
        log.debug("数据权限拦截器：mapperId={}", mapperId);
        
        // 3. 处理分页count查询（方法名以_mpCount或_COUNT结尾）
        // 需要根据原方法名查询配置
        String actualMapperId = mapperId;
        if (mapperId.endsWith("_mpCount") || mapperId.endsWith("_COUNT")) {
            // 去掉_mpCount或_COUNT后缀，获取原方法名
            actualMapperId = mapperId.replaceAll("(_mpCount|_COUNT)$", "");
            log.debug("数据权限拦截器：检测到分页count查询，原方法: {}", actualMapperId);
        }
        
        // 4. 查询该方法的数据权限配置
        IDataScopeService dataScopeService = dataScopeService();
        SysDataScopeConfig config = dataScopeService.getDataScopeConfig(actualMapperId);
        if (config == null) {
            handleUnconfiguredMapper(actualMapperId);
            return;
        }
        if (!EnableStatus.ENABLED.matches(config.getEnabled())) {
            log.debug("数据权限拦截器：方法 {} 的数据权限已显式禁用", actualMapperId);
            return;
        }

        // 1. 获取当前用户数据权限上下文。先确认 mapper 配置存在，避免无权限配置的普通查询反复计算角色数据范围。
        DataScopeContext context = null;
        try {
            context = dataScopeService.getCurrentUserDataScope(config.getResourceCode());
        } catch (Exception e) {
            handleConfiguredFailure("获取当前用户数据权限上下文失败: " + actualMapperId, e);
            return;
        }

        if (context == null || context.getUserId() == null) {
            handleConfiguredFailure("已配置数据权限但未获取到用户信息: " + actualMapperId, null);
            return;
        }
        
        // 5. 判断数据权限类型
        DataScopeType scopeType = context.resolveScopeType();
        if (scopeType == null) {
            handleConfiguredFailure("未知的数据权限类型: " + context.getMinDataScope(), null);
            return;
        }
        
        // 6. 全部数据权限，直接放行；行政区划权限中省级(level=1)也等同全部
        if (scopeType == DataScopeType.ALL) {
            log.debug("数据权限拦截器：用户拥有全部数据权限，跳过SQL改写");
            return;
        }
        if (scopeType == DataScopeType.REGION && context.isLegacyUnrestrictedProvince()) {
            log.debug("数据权限拦截器：用户为省级行政区划，视为全部数据权限，跳过SQL改写");
            return;
        }
        
        // 7. 改写SQL
        try {
            String originalSql = boundSql.getSql();
            String modifiedSql = buildDataScopeSql(originalSql, config, context, scopeType);
            
            // 使用反射修改BoundSql中的sql
            PluginUtils.MPBoundSql mpBoundSql = PluginUtils.mpBoundSql(boundSql);
            mpBoundSql.sql(modifiedSql);
            
            log.debug("数据权限拦截器：原始SQL: {}", originalSql);
            log.debug("数据权限拦截器：改写SQL: {}", modifiedSql);
            
        } catch (Exception e) {
            log.error("数据权限拦截器：SQL改写失败", e);
            handleConfiguredFailure("数据权限 SQL 改写失败: " + actualMapperId, e);
        }
    }

    private void handleUnconfiguredMapper(String mapperId) throws SQLException {
        if (properties.getUnconfiguredPolicy() == DataScopeProperties.UnconfiguredPolicy.DENY) {
            throw new SQLException("Mapper 未配置数据权限，严格策略已拒绝执行: " + mapperId);
        }
        if (warnedUnconfiguredMappers.add(mapperId)) {
            log.warn("Mapper 未配置数据权限，当前按兼容策略放行，请显式配置或确认无需数据权限: {}", mapperId);
        }
    }

    private void handleConfiguredFailure(String message, Exception cause) throws SQLException {
        if (Boolean.TRUE.equals(properties.getFailClosedOnError())) {
            throw cause == null ? new SQLException(message) : new SQLException(message, cause);
        }
        log.error("{}；当前配置为兼容放行", message, cause);
    }
    
    /**
     * 构建数据权限SQL
     */
    private String buildDataScopeSql(String originalSql, SysDataScopeConfig config, DataScopeContext context,
            DataScopeType scopeType) throws Exception {
        
        // 解析SQL
        Statement statement = CCJSqlParserUtil.parse(originalSql);
        if (!(statement instanceof Select)) {
            throw new IllegalArgumentException("数据权限只支持 SELECT 语句");
        }
        
        Select select = (Select) statement;
        PlainSelect plainSelect = resolveDataScopeTarget(select.getSelectBody());
        if (plainSelect == null) {
            throw new IllegalArgumentException("无法定位需要追加数据权限的 SELECT");
        }
        Expression where = plainSelect.getWhere();
        
        // 构建数据权限条件
        Expression dataScopeCondition = new DataScopeSqlConditions(dataScopeService()).build(config, context, scopeType);
        
        if (dataScopeCondition != null) {
            if (where != null) {
                // 原查询与数据范围可能各含 OR，整体分组后再取交集。
                AndExpression andExpression = new AndExpression(
                        DataScopeSqlConditions.wrapWithParentheses(where),
                        DataScopeSqlConditions.wrapWithParentheses(dataScopeCondition));
                plainSelect.setWhere(andExpression);
            } else {
                // 原有WHERE条件不存在，直接设置
                plainSelect.setWhere(dataScopeCondition);
            }
        }
        
        return select.toString();
    }

    /**
     * 定位真正需要追加数据权限条件的 Select。
     * MyBatis-Plus 分页 count 会把原始 SQL 包成:
     * SELECT COUNT(*) FROM (原始SQL) TOTAL
     * 此时表别名存在于子查询内部，条件必须追加到子查询而不是外层 COUNT。
     */
    private PlainSelect resolveDataScopeTarget(Select select) {
        if (!(select instanceof PlainSelect plainSelect)) {
            return null;
        }
        if (plainSelect.getFromItem() instanceof ParenthesedSelect parenthesedSelect
                && (plainSelect.getJoins() == null || plainSelect.getJoins().isEmpty())) {
            PlainSelect nestedSelect = resolveDataScopeTarget(parenthesedSelect.getSelect());
            if (nestedSelect != null) {
                return nestedSelect;
            }
        }
        return plainSelect;
    }
    
    private IDataScopeService dataScopeService() {
        IDataScopeService service = dataScopeServiceSupplier.get();
        if (service == null) {
            throw new IllegalStateException("数据权限服务尚未就绪");
        }
        return service;
    }
}
