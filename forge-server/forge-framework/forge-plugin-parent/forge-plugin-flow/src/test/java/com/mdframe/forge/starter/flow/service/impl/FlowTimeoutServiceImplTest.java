package com.mdframe.forge.starter.flow.service.impl;

import com.mdframe.forge.starter.flow.entity.FlowTask;
import com.mdframe.forge.starter.flow.enums.FlowTaskStatus;
import com.mdframe.forge.starter.flow.service.FlowNodeConfigService;
import com.mdframe.forge.starter.flow.mapper.FlowTaskMapper;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.task.api.Task;
import org.flowable.task.api.TaskQuery;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FlowTimeoutServiceImplTest {

    @Test
    void shouldNotReportSuccessBeforeNotificationChannelsAreImplemented() {
        TaskService taskService = mock(TaskService.class);
        TaskQuery taskQuery = mock(TaskQuery.class);
        Task task = mock(Task.class);
        when(taskService.createTaskQuery()).thenReturn(taskQuery);
        when(taskQuery.taskId("task-1")).thenReturn(taskQuery);
        when(taskQuery.singleResult()).thenReturn(task);
        when(task.getAssignee()).thenReturn("1001");

        FlowTimeoutServiceImpl service = new FlowTimeoutServiceImpl(
                taskService,
                mock(RuntimeService.class),
                mock(HistoryService.class),
                mock(FlowNodeConfigService.class),
                mock(FlowTaskMapper.class));

        assertThat(service.sendTimeoutNotification("task-1", "system")).isFalse();
        assertThat(service.handleTimeoutTask("task-1", "notify")).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void autoPassWritesApprovedAndApprovalResultThenPersistsTerminalStatus() {
        TaskService taskService = mock(TaskService.class);
        TaskQuery taskQuery = mock(TaskQuery.class);
        Task task = mock(Task.class);
        FlowTaskMapper flowTaskMapper = mock(FlowTaskMapper.class);
        FlowTask flowTask = new FlowTask();
        flowTask.setId("11");
        flowTask.setTaskId("task-pass");
        when(taskService.createTaskQuery()).thenReturn(taskQuery);
        when(taskQuery.taskId("task-pass")).thenReturn(taskQuery);
        when(taskQuery.singleResult()).thenReturn(task);
        when(flowTaskMapper.selectByTaskId("task-pass")).thenReturn(flowTask);

        FlowTimeoutServiceImpl service = new FlowTimeoutServiceImpl(
                taskService,
                mock(RuntimeService.class),
                mock(HistoryService.class),
                mock(FlowNodeConfigService.class),
                flowTaskMapper);

        assertThat(service.handleTimeoutTask("task-pass", "auto_pass")).isTrue();

        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(taskService).complete(eq("task-pass"), variables.capture());
        assertThat(variables.getValue()).containsEntry("approved", true);
        assertThat(variables.getValue()).containsEntry("approvalResult", "approve");
        verify(flowTaskMapper).updateById(any(FlowTask.class));
        assertThat(flowTask.getStatus()).isEqualTo(FlowTaskStatus.APPROVED.getCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void autoRejectWritesApprovedFalseAndPersistsRejected() {
        TaskService taskService = mock(TaskService.class);
        TaskQuery taskQuery = mock(TaskQuery.class);
        Task task = mock(Task.class);
        FlowTaskMapper flowTaskMapper = mock(FlowTaskMapper.class);
        FlowTask flowTask = new FlowTask();
        flowTask.setId("12");
        flowTask.setTaskId("task-reject");
        when(taskService.createTaskQuery()).thenReturn(taskQuery);
        when(taskQuery.taskId("task-reject")).thenReturn(taskQuery);
        when(taskQuery.singleResult()).thenReturn(task);
        when(flowTaskMapper.selectByTaskId("task-reject")).thenReturn(flowTask);

        FlowTimeoutServiceImpl service = new FlowTimeoutServiceImpl(
                taskService,
                mock(RuntimeService.class),
                mock(HistoryService.class),
                mock(FlowNodeConfigService.class),
                flowTaskMapper);

        assertThat(service.handleTimeoutTask("task-reject", "auto_reject")).isTrue();

        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(taskService).complete(eq("task-reject"), variables.capture());
        assertThat(variables.getValue()).containsEntry("approved", false);
        assertThat(variables.getValue()).containsEntry("approvalResult", "reject");
        assertThat(flowTask.getStatus()).isEqualTo(FlowTaskStatus.REJECTED.getCode());
    }
}
