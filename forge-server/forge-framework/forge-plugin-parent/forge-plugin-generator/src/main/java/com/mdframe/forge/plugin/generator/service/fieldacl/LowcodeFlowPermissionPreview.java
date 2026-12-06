package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.fasterxml.jackson.databind.JsonNode;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessFlowService;
import com.mdframe.forge.plugin.generator.vo.businessapp.BusinessFlowBindingVO;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider.Endpoint;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider.Operation;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
class LowcodeFlowPermissionPreview {

    private static final String BUSINESS_FLOW = "/ai/business/flow/";
    private static final String START_FLOW = "ai:businessFlow:start";
    private static final String START_PROCESS = "ai:businessProcess:start";
    private static final String VIEW_DOCUMENT = "ai:businessDocument:view";
    private static final String TASK_CONDITION = "须有分配给此成员的有效待办，并符合当前节点规则";
    private static final String START_CONDITION = "单据须可访问、状态允许发起，且符合流程的发起条件";
    private static final Set<String> MANUAL_MODES = Set.of("MANUAL", "BOTH", "MANUAL_AND_TRIGGER", "MANUAL_TRIGGER");
    private static final Pattern CODE = Pattern.compile("^[\\w-]+$");

    private final ObjectProvider<BusinessFlowService> businessFlows;

    List<Operation> describe(String objectCode, String configKey, JsonNode options, boolean mobile,
                             boolean formOnly, boolean customLayout, boolean createAndSubmit, String createProcess) {
        if (customLayout) {
            return List.of();
        }
        List<Operation> result = new ArrayList<>();
        addProcessActions(result, options, configKey, mobile, formOnly, createProcess);
        BusinessFlowBindingVO binding = binding(objectCode);
        if (!result.isEmpty() || binding != null) {
            result.add(new Operation("handleApproval", "处理动态表单待办", "POST", BUSINESS_FLOW + "task-action", null,
                    List.of(), TASK_CONDITION, List.of(new Endpoint("GET", BUSINESS_FLOW + "task-form-context"))));
        }
        if (isManual(binding) && (!formOnly || createAndSubmit)) {
            List<String> permissions = mobile ? List.of(START_FLOW, VIEW_DOCUMENT) : List.of(START_FLOW);
            result.add(new Operation("startFlow", "发起主流程", "POST", BUSINESS_FLOW + "start", null,
                    permissions, START_CONDITION, startPrerequisites(
                            BUSINESS_FLOW + "start-config/" + objectCode, configKey, formOnly)));
            if (!formOnly) {
                result.add(new Operation("resubmitFlow", "修改后重提", "POST", BUSINESS_FLOW + "resubmit", null,
                        permissions, "须有待修改的单据和重新提交权限", List.of()));
            }
        }
        return List.copyOf(result);
    }

    private void addProcessActions(List<Operation> result, JsonNode options, String configKey, boolean mobile,
                                   boolean formOnly, String createProcess) {
        for (JsonNode action : options.path("runtimeActions")) {
            if (!"START_PROCESS".equals(action.path("actionType").asText()) || !visible(action, mobile, formOnly)) {
                continue;
            }
            String application = action.path("applicationCode").asText();
            String process = action.path("processCode").asText();
            if (mobile && formOnly && !process.equals(createProcess)) {
                continue;
            }
            if (!CODE.matcher(application).matches() || !CODE.matcher(process).matches()) {
                continue;
            }
            String path = "/ai/business/process/runtime/" + application + "/" + process;
            String permission = StringUtils.trimToNull(action.path("permissionCode").asText());
            List<String> permissions = permission == null || START_PROCESS.equals(permission)
                    ? List.of(START_PROCESS) : List.of(START_PROCESS, permission);
            String key = action.path("key").asText("startProcess:" + process);
            result.add(new Operation(key, action.path("label").asText("发起业务流程"), "POST", path + "/start", null,
                    permissions, START_CONDITION, startPrerequisites(
                            path + "/start-config", configKey, formOnly)));
        }
    }

    private boolean visible(JsonNode action, boolean mobile, boolean formOnly) {
        if (!action.path("visible").asBoolean(true)) {
            return false;
        }
        String position = action.path("position").asText("row");
        return formOnly ? mobile || "form".equals(position) : !"toolbar".equals(position) || !mobile;
    }

    private List<Endpoint> startPrerequisites(String startConfig, String configKey, boolean create) {
        Endpoint config = new Endpoint("GET", startConfig);
        return create ? List.of(config, new Endpoint("POST", LowcodeRuntimeOperations.CRUD + configKey)) : List.of(config);
    }

    private BusinessFlowBindingVO binding(String objectCode) {
        if (objectCode == null || !CODE.matcher(objectCode).matches()) {
            return null;
        }
        BusinessFlowService service = businessFlows.getIfAvailable();
        BusinessFlowBindingVO binding = service == null ? null : service.getFlowBinding(objectCode);
        return binding != null && StringUtils.isNotBlank(binding.getFlowModelKey()) ? binding : null;
    }

    private boolean isManual(BusinessFlowBindingVO binding) {
        return binding != null && !EnableStatus.DISABLED.matches(binding.getStatus()) && MANUAL_MODES.contains(
                StringUtils.defaultIfBlank(binding.getStartMode(), "MANUAL").trim().toUpperCase(Locale.ROOT));
    }
}
