package com.mdframe.forge.starter.excel.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.starter.core.context.LoginUserContextHolder;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.excel.core.DynamicExportEngine;
import com.mdframe.forge.starter.excel.enums.AsyncExportStatus;
import com.mdframe.forge.starter.excel.model.AsyncExportTask;
import com.mdframe.forge.starter.excel.service.AsyncExportService;
import com.mdframe.forge.starter.excel.service.impl.AsyncExportServiceImpl;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.http.ResponseEntity;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;

class AsyncExportSecurityContractTest {

    @Test
    void failedTaskShouldStoreAndReturnOnlyStablePublicMessage() {
        String internalMessage = "jdbc:mysql://db.internal/forge?password=secret";
        DynamicExportEngine failingEngine = new DynamicExportEngine(null) {
            @Override
            public void exportToStream(OutputStream outputStream, String configKey,
                                       Map<String, Object> queryParams) {
                throw new IllegalStateException(internalMessage);
            }
        };
        AsyncExportServiceImpl service = new AsyncExportServiceImpl(failingEngine);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stubLogin(session, 7L, 1L);

            String taskId = service.submitExportTask("users", Map.of(), "users.xlsx");
            AsyncExportTask storedTask = waitForTerminal(service, taskId);

            assertThat(storedTask.getStatus()).isEqualTo(AsyncExportStatus.FAILED.getCode());
            assertThat(storedTask.getErrorMessage())
                    .isEqualTo(AsyncExportTask.PUBLIC_FAILURE_MESSAGE)
                    .doesNotContain(internalMessage);
            assertThat(storedTask.getCreateBy()).isEqualTo(7L);
            assertThat(storedTask.getTenantId()).isEqualTo(1L);

            ExcelEnhancedController controller = new ExcelEnhancedController(null, service);
            ResponseEntity<AsyncExportTask> statusResponse = controller.getExportTaskStatus(taskId);
            ResponseEntity<Map<String, Object>> resultResponse = controller.getExportResult(taskId);

            assertThat(statusResponse.getBody()).isNotNull();
            assertThat(statusResponse.getBody().getErrorMessage()).isEqualTo(AsyncExportTask.PUBLIC_FAILURE_MESSAGE);
            assertThat(statusResponse.getBody().getFilePath()).isNull();
            assertThat(resultResponse.getBody())
                    .containsEntry("errorMessage", AsyncExportTask.PUBLIC_FAILURE_MESSAGE)
                    .doesNotContainValue(internalMessage);
        }
    }

    @Test
    void otherUserShouldNotReadExportTask() {
        DynamicExportEngine engine = unusedEngine();
        AsyncExportServiceImpl service = new AsyncExportServiceImpl(engine);
        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stubLogin(session, 7L, 1L);
            String taskId = service.submitExportTask("users", Map.of(), "users.xlsx");

            stubLogin(session, 8L, 1L);
            assertThatThrownBy(() -> service.getTaskStatus(taskId))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无权访问该导出任务");
            assertThatThrownBy(() -> service.downloadFile(taskId))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无权访问该导出任务");
        }
    }

    @Test
    void otherTenantShouldNotReadExportTask() {
        AsyncExportServiceImpl service = new AsyncExportServiceImpl(unusedEngine());
        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stubLogin(session, 7L, 1L);
            String taskId = service.submitExportTask("users", Map.of(), "users.xlsx");

            stubLogin(session, 7L, 2L);
            assertThatThrownBy(() -> service.getTaskStatus(taskId))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无权访问该导出任务");
        }
    }

    @Test
    void missingLoginContextShouldRejectSubmit() {
        AsyncExportServiceImpl service = new AsyncExportServiceImpl(unusedEngine());
        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(null);
            assertThatThrownBy(() -> service.submitExportTask("users", Map.of(), "users.xlsx"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("缺少可信用户或租户");
        }
    }

    @Test
    void successfulExportRestoresContextAndPublishesCompletedAfterFileWrite() {
        AtomicLong seenUserId = new AtomicLong();
        AtomicLong seenTenantId = new AtomicLong();
        AtomicReference<String> seenHolderUser = new AtomicReference<>();
        DynamicExportEngine engine = new DynamicExportEngine(null) {
            @Override
            public void exportToStream(OutputStream outputStream, String configKey,
                                       Map<String, Object> queryParams) {
                LoginUser current = SessionHelper.getLoginUser();
                if (current != null) {
                    seenUserId.set(current.getUserId());
                    seenTenantId.set(current.getTenantId());
                }
                LoginUser holderUser = LoginUserContextHolder.current();
                if (holderUser != null) {
                    seenHolderUser.set(holderUser.getUsername());
                }
                if (TenantContextHolder.getTenantId() != null) {
                    seenTenantId.compareAndSet(0L, TenantContextHolder.getTenantId());
                }
                try {
                    outputStream.write("xlsx-bytes".getBytes(StandardCharsets.UTF_8));
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        AsyncExportServiceImpl service = new AsyncExportServiceImpl(engine, Runnable::run);
        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stubLogin(session, 7L, 1L);
            String taskId = service.submitExportTask("users", Map.of(), "users.xlsx");
            AsyncExportTask task = service.getTaskStatus(taskId);

            assertThat(task.getStatus()).isEqualTo(AsyncExportStatus.COMPLETED.getCode());
            assertThat(task.getFilePath()).isNotBlank();
            assertThat(service.downloadFile(taskId)).isEqualTo("xlsx-bytes".getBytes(StandardCharsets.UTF_8));
            assertThat(seenHolderUser.get()).isEqualTo("exporter");
            assertThat(LoginUserContextHolder.current()).isNull();
        }
    }

    @Test
    void exportCancelsTemporaryIgnoreTenantAndRestoresCallerContext() {
        AtomicLong seenTenantId = new AtomicLong();
        AtomicReference<Boolean> seenIgnoreTenant = new AtomicReference<>();
        DynamicExportEngine engine = new DynamicExportEngine(null) {
            @Override
            public void exportToStream(OutputStream outputStream, String configKey,
                                       Map<String, Object> queryParams) {
                seenTenantId.set(TenantContextHolder.getTenantId() == null ? -1L : TenantContextHolder.getTenantId());
                seenIgnoreTenant.set(TenantContextHolder.isIgnore());
                try {
                    outputStream.write("xlsx-bytes".getBytes(StandardCharsets.UTF_8));
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        AsyncExportServiceImpl service = new AsyncExportServiceImpl(engine, Runnable::run);
        TenantContextHolder.setTenantId(99L);
        TenantContextHolder.setIgnore(true);
        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stubLogin(session, 7L, 1L);
            String taskId = service.submitExportTask("users", Map.of(), "users.xlsx");
            AsyncExportTask task = service.getTaskStatus(taskId);

            assertThat(task.getStatus()).isEqualTo(AsyncExportStatus.COMPLETED.getCode());
            assertThat(seenTenantId.get()).isEqualTo(1L);
            assertThat(seenIgnoreTenant.get()).isFalse();
            assertThat(TenantContextHolder.getTenantId()).isEqualTo(99L);
            assertThat(TenantContextHolder.isIgnore()).isTrue();
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void expiredTaskShouldNotBeReadable() {
        AsyncExportServiceImpl service = new AsyncExportServiceImpl(unusedEngine(), Runnable::run);
        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stubLogin(session, 7L, 1L);
            String taskId = service.submitExportTask("users", Map.of(), "users.xlsx");
            AsyncExportTask task = service.getTaskStatus(taskId);
            task.setExpireTime(LocalDateTime.now().minusMinutes(1));

            assertThatThrownBy(() -> service.getTaskStatus(taskId))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("导出任务已过期");
            assertThatThrownBy(() -> service.downloadFile(taskId))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("导出任务已过期");
        }
    }

    @Test
    void publicStatusShouldReturnCopyAndSerializationShouldHideInternalPath() throws Exception {
        String internalPath = "/private/export/users.xlsx";
        AsyncExportTask internalTask = new AsyncExportTask();
        internalTask.setTaskId("task-1");
        internalTask.setStatus(AsyncExportStatus.COMPLETED.getCode());
        internalTask.setFilePath(internalPath);

        AsyncExportService service = new AsyncExportService() {
            @Override
            public String submitExportTask(String configKey, Map<String, Object> queryParams, String fileName) {
                throw new UnsupportedOperationException();
            }

            @Override
            public AsyncExportTask getTaskStatus(String taskId) {
                return internalTask;
            }

            @Override
            public byte[] downloadFile(String taskId) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void cleanupExpiredTasks() {
                throw new UnsupportedOperationException();
            }
        };
        ExcelEnhancedController controller = new ExcelEnhancedController(null, service);

        AsyncExportTask publicTask = controller.getExportTaskStatus("task-1").getBody();

        assertThat(publicTask).isNotNull().isNotSameAs(internalTask);
        assertThat(publicTask.getFilePath()).isNull();
        assertThat(new ObjectMapper().writeValueAsString(internalTask))
                .doesNotContain("filePath", internalPath);
    }

    private static DynamicExportEngine unusedEngine() {
        return new DynamicExportEngine(null) {
            @Override
            public void exportToStream(OutputStream outputStream, String configKey,
                                       Map<String, Object> queryParams) {
                throw new IllegalStateException("unused");
            }
        };
    }

    private static void stubLogin(MockedStatic<SessionHelper> session, Long userId, Long tenantId) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(userId);
        loginUser.setTenantId(tenantId);
        loginUser.setUsername("exporter");
        session.when(SessionHelper::getLoginUser).thenReturn(loginUser);
        session.when(SessionHelper::getUserId).thenReturn(userId);
        session.when(SessionHelper::getTenantId).thenReturn(tenantId);
    }

    private static AsyncExportTask waitForTerminal(AsyncExportServiceImpl service, String taskId) {
        for (int i = 0; i < 50; i++) {
            AsyncExportTask task = service.getTaskStatus(taskId);
            if (task != null && !AsyncExportStatus.PROCESSING.matches(task.getStatus())) {
                return task;
            }
            try {
                Thread.sleep(20);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(exception);
            }
        }
        return service.getTaskStatus(taskId);
    }
}
