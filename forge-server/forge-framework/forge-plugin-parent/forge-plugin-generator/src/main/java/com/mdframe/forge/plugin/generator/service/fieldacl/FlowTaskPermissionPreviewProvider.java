package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
class FlowTaskPermissionPreviewProvider implements RuntimePagePermissionPreviewProvider {

    private static final String TASK = "/api/flow/task/";
    private static final String BUSINESS_FLOW = "/ai/business/flow/";
    private static final String TASK_POLICY = "须是此成员可处理的待办，并符合任务节点配置";

    @Override
    public Optional<Preview> resolve(String resourcePath, LoginUser subject) {
        String path = StringUtils.substringBefore(StringUtils.defaultString(resourcePath), "?");
        if (("pc".equals(subject.getUserClient()) && "/flow/todo".equals(path))
                || ("h5".equals(subject.getUserClient()) && "/pages/todo".equals(path))) {
            return Optional.of(new Preview(todoSection()));
        }
        return Optional.empty();
    }

    static Section todoSection() {
        return new Section("todo", "待办审批", null, null,
                new Scope("FLOW_TASK", "查询此成员的待办任务，办理权限按任务和流程节点判定"),
                List.of(
                        new Operation("todo", "查看待办", "GET", TASK + "todo", null),
                        taskAction("taskDetail", "查看待办详情"),
                        taskAction("approve", "同意"),
                        taskAction("reject", "驳回"),
                        new Operation("submitTaskForm", "提交动态表单审批", "POST", BUSINESS_FLOW + "task-action", null,
                                List.of(), TASK_POLICY, List.of(new Endpoint("GET", BUSINESS_FLOW + "task-form-context")))));
    }

    private static Operation taskAction(String key, String label) {
        // FlowTaskController 对这些动作豁免 API 资源校验，由任务身份与节点策略判定。
        return new Operation(key, label, null, null, null, List.of(), TASK_POLICY, List.of());
    }
}
