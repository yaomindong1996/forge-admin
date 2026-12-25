package com.mdframe.forge.starter.flow.service.impl;

import com.mdframe.forge.starter.flow.entity.FlowBusiness;
import com.mdframe.forge.starter.flow.entity.FlowModel;
import com.mdframe.forge.starter.flow.enums.FlowModelStatus;
import com.mdframe.forge.starter.flow.mapper.FlowBusinessMapper;
import com.mdframe.forge.starter.flow.service.FlowErrorLogService;
import com.mdframe.forge.starter.flow.service.FlowModelService;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.EndEvent;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.SequenceFlow;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.UserTask;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.repository.ProcessDefinitionQuery;
import org.flowable.engine.runtime.ProcessInstance;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FlowInstanceServiceTenantDefinitionTest {

    @AfterEach
    void clearTenantContext() {
        TenantContextHolder.clear();
    }

    @Test
    void startUsesCurrentTenantBoundDefinitionInsteadOfGlobalLatestKey() {
        TenantContextHolder.setTenantId(7L);
        ProcessEngine processEngine = mock(ProcessEngine.class);
        RepositoryService repositoryService = mock(RepositoryService.class);
        ProcessDefinitionQuery definitionQuery = mock(ProcessDefinitionQuery.class);
        ProcessDefinition tenantDefinition = mock(ProcessDefinition.class);
        RuntimeService runtimeService = mock(RuntimeService.class);
        ProcessInstance processInstance = mock(ProcessInstance.class);
        FlowBusinessMapper businessMapper = mock(FlowBusinessMapper.class);
        FlowModelService flowModelService = mock(FlowModelService.class);

        FlowModel tenantModel = publishedModel(7L, "market_expense_approval", "market_expense_approval:1:tenant-7");
        when(flowModelService.getModelByKeyAndTenant("market_expense_approval", 7L)).thenReturn(tenantModel);

        when(processEngine.getRepositoryService()).thenReturn(repositoryService);
        when(repositoryService.createProcessDefinitionQuery()).thenReturn(definitionQuery);
        when(definitionQuery.processDefinitionId("market_expense_approval:1:tenant-7")).thenReturn(definitionQuery);
        when(definitionQuery.singleResult()).thenReturn(tenantDefinition);
        when(tenantDefinition.getId()).thenReturn("market_expense_approval:1:tenant-7");
        when(tenantDefinition.getKey()).thenReturn("market_expense_approval");
        when(tenantDefinition.isSuspended()).thenReturn(false);
        when(repositoryService.getBpmnModel("market_expense_approval:1:tenant-7")).thenReturn(simpleModel());
        when(runtimeService.startProcessInstanceById(
                eq("market_expense_approval:1:tenant-7"), any(), anyMap()))
                .thenReturn(processInstance);
        when(processInstance.getId()).thenReturn("pi-tenant-7");

        FlowInstanceServiceImpl service = newService(
                processEngine, runtimeService, businessMapper, flowModelService);

        service.startProcess("market_expense_approval", "expense-1", "expense", "报销",
                Map.of(), "9", "张三", "12", "研发部");

        verify(definitionQuery).processDefinitionId("market_expense_approval:1:tenant-7");
        verify(definitionQuery, never()).processDefinitionKey(any());
        verify(definitionQuery, never()).latestVersion();
        verify(runtimeService).startProcessInstanceById(
                eq("market_expense_approval:1:tenant-7"), eq("expense-1"), anyMap());
        verify(businessMapper).insert(any(FlowBusiness.class));
    }

    @Test
    void suspendedTenantModelDoesNotStartAnotherTenantsActiveDefinition() {
        TenantContextHolder.setTenantId(7L);
        ProcessEngine processEngine = mock(ProcessEngine.class);
        RepositoryService repositoryService = mock(RepositoryService.class);
        RuntimeService runtimeService = mock(RuntimeService.class);
        FlowBusinessMapper businessMapper = mock(FlowBusinessMapper.class);
        FlowModelService flowModelService = mock(FlowModelService.class);

        FlowModel suspended = publishedModel(7L, "market_expense_approval", "market_expense_approval:1:tenant-7");
        suspended.setStatus(FlowModelStatus.SUSPENDED.getCode());
        when(flowModelService.getModelByKeyAndTenant("market_expense_approval", 7L)).thenReturn(suspended);

        FlowInstanceServiceImpl service = newService(
                processEngine, runtimeService, businessMapper, flowModelService);

        assertThatThrownBy(() -> service.startProcess(
                "market_expense_approval", "expense-2", "expense", "报销",
                Map.of(), "9", "张三", "12", "研发部"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("挂起");

        verify(runtimeService, never()).startProcessInstanceById(any(), any(), anyMap());
        verify(businessMapper, never()).insert(any(FlowBusiness.class));
        verify(repositoryService, never()).createProcessDefinitionQuery();
    }

    private static FlowInstanceServiceImpl newService(ProcessEngine processEngine,
                                                      RuntimeService runtimeService,
                                                      FlowBusinessMapper businessMapper,
                                                      FlowModelService flowModelService) {
        FlowInstanceServiceImpl service = new FlowInstanceServiceImpl();
        ReflectionTestUtils.setField(service, "processEngine", processEngine);
        ReflectionTestUtils.setField(service, "runtimeService", runtimeService);
        ReflectionTestUtils.setField(service, "flowBusinessMapper", businessMapper);
        ReflectionTestUtils.setField(service, "flowErrorLogService", mock(FlowErrorLogService.class));
        ReflectionTestUtils.setField(service, "flowModelService", flowModelService);
        return service;
    }

    private static FlowModel publishedModel(Long tenantId, String modelKey, String processDefinitionId) {
        FlowModel model = new FlowModel();
        model.setId("model-" + tenantId);
        model.setTenantId(tenantId);
        model.setModelKey(modelKey);
        model.setStatus(FlowModelStatus.PUBLISHED.getCode());
        model.setProcessDefinitionId(processDefinitionId);
        model.setBpmnXml("<definitions/>");
        return model;
    }

    private static BpmnModel simpleModel() {
        BpmnModel model = new BpmnModel();
        Process process = new Process();
        process.setId("market_expense_approval");
        model.addProcess(process);

        StartEvent start = new StartEvent();
        start.setId("start");
        UserTask task = new UserTask();
        task.setId("approve");
        task.setAssignee("42");
        EndEvent end = new EndEvent();
        end.setId("end");
        process.addFlowElement(start);
        process.addFlowElement(task);
        process.addFlowElement(end);
        process.addFlowElement(new SequenceFlow("start", "approve"));
        process.addFlowElement(new SequenceFlow("approve", "end"));
        return model;
    }
}
