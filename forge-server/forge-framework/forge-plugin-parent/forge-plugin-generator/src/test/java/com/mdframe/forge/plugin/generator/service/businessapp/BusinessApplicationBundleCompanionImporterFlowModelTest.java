package com.mdframe.forge.plugin.generator.service.businessapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.flow.client.FlowClient;
import com.mdframe.forge.flow.client.FlowResult;
import com.mdframe.forge.plugin.generator.service.businessprocess.BusinessProcessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("bundle companion flowModels import must not republish existing models")
class BusinessApplicationBundleCompanionImporterFlowModelTest {

    @Mock
    private BusinessAppService businessAppService;
    @Mock
    private BusinessBindingService bindingService;
    @Mock
    private BusinessExtensionService extensionService;
    @Mock
    private BusinessProcessService processService;
    @Mock
    private BusinessTriggerService triggerService;
    @Mock
    private BusinessDocumentConfigService documentConfigService;
    @Mock
    private com.mdframe.forge.plugin.print.service.PrintTemplateService printTemplateService;
    @Mock
    private com.mdframe.forge.plugin.print.service.PrintTemplateVersionService printTemplateVersionService;
    @Mock
    private com.mdframe.forge.plugin.print.service.PrintBindingService printBindingService;
    @Mock
    private ObjectProvider<FlowClient> flowClientProvider;
    @Mock
    private FlowClient flowClient;

    private BusinessApplicationBundleCompanionImporter importer;

    @BeforeEach
    void setUp() {
        importer = new BusinessApplicationBundleCompanionImporter(
                new ObjectMapper(),
                businessAppService,
                bindingService,
                extensionService,
                processService,
                triggerService,
                documentConfigService,
                printTemplateService,
                printTemplateVersionService,
                printBindingService,
                flowClientProvider);
        when(flowClientProvider.getIfAvailable()).thenReturn(flowClient);
    }

    @Test
    @DisplayName("existing suspended model is reused and not deployed")
    void existingSuspendedModelIsNotDeployed() {
        when(flowClient.getModelByKey("market_expense_approval")).thenReturn(FlowResult.success(existingModel(2)));

        List<String> warnings = importFlowModel();

        verify(flowClient, never()).restoreOrCreateModel(anyMap());
        verify(flowClient, never()).createModel(anyMap());
        verify(flowClient, never()).updateModel(anyMap());
        verify(flowClient, never()).deployModel(anyString());
        assertTrue(warnings.stream().anyMatch(item -> item.contains("已存在") && item.contains("不自动发布")));
    }

    @Test
    @DisplayName("existing designing model is not auto-published")
    void existingDesigningModelIsNotDeployed() {
        when(flowClient.getModelByKey("market_expense_approval")).thenReturn(FlowResult.success(existingModel(0)));

        importFlowModel();

        verify(flowClient, never()).deployModel(anyString());
        verify(flowClient, never()).updateModel(anyMap());
    }

    @Test
    @DisplayName("newly created model is still deployed on import")
    void createdModelIsDeployed() {
        when(flowClient.getModelByKey("market_expense_approval")).thenReturn(FlowResult.success(null));
        when(flowClient.restoreOrCreateModel(anyMap())).thenReturn(FlowResult.success(createdModel()));
        when(flowClient.deployModel("new-model")).thenReturn(FlowResult.success("deployment-1"));

        importFlowModel();

        verify(flowClient).restoreOrCreateModel(anyMap());
        verify(flowClient).deployModel("new-model");
    }

    private List<String> importFlowModel() {
        Map<String, Object> flowModel = new LinkedHashMap<>();
        flowModel.put("modelKey", "market_expense_approval");
        flowModel.put("modelName", "费用报销审批");
        flowModel.put("bpmnXml", "<definitions/>");
        flowModel.put("deployOnImport", true);
        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("flowModels", List.of(flowModel));
        List<String> warnings = new ArrayList<>();
        importer.restoreCompanions(1L, "expense_dbg", bundle, Map.of(), Map.of(), warnings);
        return warnings;
    }

    private static Map<String, Object> existingModel(int status) {
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("id", "existing-model");
        model.put("modelKey", "market_expense_approval");
        model.put("status", status);
        model.put("deploymentId", "deployment-old");
        model.put("bpmnXml", "<existing/>");
        return model;
    }

    private static Map<String, Object> createdModel() {
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("id", "new-model");
        model.put("modelKey", marketKey());
        model.put("status", 0);
        return model;
    }

    private static String marketKey() {
        return "market_expense_approval";
    }
}
