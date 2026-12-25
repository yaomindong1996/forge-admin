package com.mdframe.forge.starter.excel.service.impl;

import com.mdframe.forge.starter.core.context.LoginUserContextHolder;
import com.mdframe.forge.starter.core.context.LoginUserSnapshot;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.excel.core.DynamicExportEngine;
import com.mdframe.forge.starter.excel.enums.AsyncExportStatus;
import com.mdframe.forge.starter.excel.model.AsyncExportTask;
import com.mdframe.forge.starter.excel.service.AsyncExportService;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import com.mdframe.forge.starter.tenant.datasource.TenantBusinessDataSourceTaskDecorator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * 异步导出服务实现
 */
@Slf4j
@Service
public class AsyncExportServiceImpl implements AsyncExportService {

    private final DynamicExportEngine dynamicExportEngine;
    private final Executor exportExecutor;
    private final TenantBusinessDataSourceTaskDecorator dataSourceTaskDecorator;

    /**
     * 任务存储（生产环境建议用 Redis）
     */
    private final Map<String, AsyncExportTask> taskStore = new ConcurrentHashMap<>();

    /**
     * 临时文件目录
     */
    private static final String TEMP_DIR = System.getProperty("java.io.tmpdir") + "/forge-excel-export/";

    static {
        try {
            Files.createDirectories(Paths.get(TEMP_DIR));
        } catch (IOException e) {
            log.warn("创建临时目录失败", e);
        }
    }

    public AsyncExportServiceImpl(DynamicExportEngine dynamicExportEngine) {
        this(dynamicExportEngine, defaultExecutor(), null);
    }

    public AsyncExportServiceImpl(DynamicExportEngine dynamicExportEngine,
                                  TenantBusinessDataSourceTaskDecorator dataSourceTaskDecorator) {
        this(dynamicExportEngine, defaultExecutor(), dataSourceTaskDecorator);
    }

    @Autowired
    public AsyncExportServiceImpl(DynamicExportEngine dynamicExportEngine,
                                  ObjectProvider<TenantBusinessDataSourceTaskDecorator> dataSourceTaskDecorator) {
        this(dynamicExportEngine, defaultExecutor(),
                dataSourceTaskDecorator == null ? null : dataSourceTaskDecorator.getIfAvailable());
    }

    public AsyncExportServiceImpl(DynamicExportEngine dynamicExportEngine, Executor exportExecutor) {
        this(dynamicExportEngine, exportExecutor, null);
    }

    private static Executor defaultExecutor() {
        return Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "forge-excel-export");
            thread.setDaemon(true);
            return thread;
        });
    }

    public AsyncExportServiceImpl(DynamicExportEngine dynamicExportEngine, Executor exportExecutor,
                           TenantBusinessDataSourceTaskDecorator dataSourceTaskDecorator) {
        this.dynamicExportEngine = dynamicExportEngine;
        this.exportExecutor = exportExecutor;
        this.dataSourceTaskDecorator = dataSourceTaskDecorator;
    }

    @Override
    public String submitExportTask(String configKey, Map<String, Object> queryParams, String fileName) {
        LoginUser loginUser = SessionHelper.getLoginUser();
        if (loginUser == null || loginUser.getUserId() == null || loginUser.getUserId() <= 0
                || loginUser.getTenantId() == null || loginUser.getTenantId() <= 0) {
            throw new BusinessException(401, "导出任务缺少可信用户或租户");
        }
        LoginUser snapshot = LoginUserSnapshot.copy(loginUser);
        String taskId = UUID.randomUUID().toString().replace("-", "");

        AsyncExportTask task = new AsyncExportTask();
        task.setTaskId(taskId);
        task.setConfigKey(configKey);
        task.setFileName(fileName != null ? fileName : configKey + "_" + System.currentTimeMillis() + ".xlsx");
        task.setStatus(AsyncExportStatus.PROCESSING.getCode());
        task.setCreateBy(snapshot.getUserId());
        task.setTenantId(snapshot.getTenantId());
        task.setCreateTime(LocalDateTime.now());
        task.setExpireTime(LocalDateTime.now().plusHours(24));

        taskStore.put(taskId, task);

        Runnable exportWork = () -> executeExport(taskId, configKey, queryParams, snapshot);
        Runnable tenantAwareWork = dataSourceTaskDecorator == null
                ? exportWork
                : dataSourceTaskDecorator.decorate(exportWork);
        exportExecutor.execute(tenantAwareWork);

        log.info("提交异步导出任务：taskId={}, configKey={}", taskId, configKey);
        return taskId;
    }

    private void executeExport(String taskId, String configKey, Map<String, Object> queryParams, LoginUser snapshot) {
        AsyncExportTask task = taskStore.get(taskId);
        if (task == null) {
            return;
        }

        Long previousTenantId = TenantContextHolder.getTenantId();
        Boolean previousIgnoreTenant = TenantContextHolder.getIgnoreValue();
        try (LoginUserContextHolder.Scope ignored = LoginUserContextHolder.open(snapshot)) {
            TenantContextHolder.setIgnore(false);
            TenantContextHolder.setTenantId(snapshot.getTenantId());
            writeExportFile(task, configKey, queryParams);
        } catch (Exception e) {
            log.error("异步导出失败：taskId={}", taskId, e);
            task.setFilePath(null);
            task.setFileSize(null);
            task.setErrorMessage(AsyncExportTask.PUBLIC_FAILURE_MESSAGE);
            task.setFinishTime(LocalDateTime.now());
            task.setStatus(AsyncExportStatus.FAILED.getCode());
        } finally {
            restoreTenantContext(previousTenantId, previousIgnoreTenant);
        }
    }

    private static void restoreTenantContext(Long tenantId, Boolean ignoreTenant) {
        TenantContextHolder.clear();
        if (tenantId != null) {
            TenantContextHolder.setTenantId(tenantId);
        }
        if (ignoreTenant != null) {
            TenantContextHolder.setIgnore(ignoreTenant);
        }
    }

    private void writeExportFile(AsyncExportTask task, String configKey, Map<String, Object> queryParams) {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            dynamicExportEngine.exportToStream(outputStream, configKey, queryParams);

            String filePath = TEMP_DIR + task.getTaskId() + ".xlsx";
            File file = new File(filePath);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                outputStream.writeTo(fos);
                fos.getFD().sync();
            }

            task.setFilePath(filePath);
            task.setFileSize(file.length());
            task.setFinishTime(LocalDateTime.now());
            task.setStatus(AsyncExportStatus.COMPLETED.getCode());

            log.info("异步导出完成：taskId={}, filePath={}, size={}", task.getTaskId(), filePath, file.length());
        } catch (Exception e) {
            throw e instanceof RuntimeException runtimeException ? runtimeException : new RuntimeException(e);
        }
    }

    @Override
    public AsyncExportTask getTaskStatus(String taskId) {
        AsyncExportTask task = taskStore.get(taskId);
        assertTaskOwner(task);
        return task;
    }

    @Override
    public byte[] downloadFile(String taskId) {
        AsyncExportTask task = taskStore.get(taskId);
        assertTaskOwner(task);
        if (task == null || !AsyncExportStatus.COMPLETED.matches(task.getStatus()) || task.getFilePath() == null) {
            throw new RuntimeException("任务不存在或文件未生成");
        }

        try {
            Path path = Paths.get(task.getFilePath());
            return Files.readAllBytes(path);
        } catch (IOException e) {
            throw new RuntimeException("读取文件失败", e);
        }
    }

    @Override
    @Scheduled(fixedDelay = 3600000)
    public void cleanupExpiredTasks() {
        LocalDateTime now = LocalDateTime.now();
        taskStore.entrySet().removeIf(entry -> {
            AsyncExportTask task = entry.getValue();
            if (task.getExpireTime() != null && task.getExpireTime().isBefore(now)) {
                if (task.getFilePath() != null) {
                    try {
                        Files.deleteIfExists(Paths.get(task.getFilePath()));
                    } catch (IOException e) {
                        log.warn("删除过期文件失败：{}", task.getFilePath(), e);
                    }
                }
                log.info("清理过期任务：taskId={}", entry.getKey());
                return true;
            }
            return false;
        });
    }

    private void assertTaskOwner(AsyncExportTask task) {
        if (task == null) {
            return;
        }
        LoginUser loginUser = SessionHelper.getLoginUser();
        Long currentUserId = loginUser == null ? null : loginUser.getUserId();
        Long currentTenantId = loginUser == null ? null : loginUser.getTenantId();
        if (currentUserId == null
                || currentTenantId == null
                || !Objects.equals(task.getCreateBy(), currentUserId)
                || !Objects.equals(task.getTenantId(), currentTenantId)) {
            throw new BusinessException(403, "无权访问该导出任务");
        }
        if (task.getExpireTime() != null && task.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(403, "导出任务已过期");
        }
    }
}
