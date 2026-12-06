package com.mdframe.forge.starter.datascope.fieldacl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 从当前实例已注册的 HTTP 处理器发现代码页面的字段权限绑定。 */
@Component
@RequiredArgsConstructor
public class FieldAclCatalog {

    private final ApplicationContext context;
    private final ObjectProvider<TargetProvider> providers;

    public List<Target> listTargets(Long tenantId) {
        Map<String, Target> targets = codeTargets();
        providers.orderedStream().flatMap(provider -> provider.listTargets(tenantId).stream())
                .forEach(target -> targets.putIfAbsent(target.objectCode(), target));
        return targets.values().stream().sorted(Comparator.comparing(Target::label)).toList();
    }

    public Target findTarget(Long tenantId, String objectCode) {
        String code = objectCode.trim();
        Target target = codeTargets().get(code);
        if (target != null) {
            return target;
        }
        return providers.orderedStream().map(provider -> provider.findTarget(tenantId, code))
                .filter(Objects::nonNull).findFirst().orElse(null);
    }

    public Target findCodePageTarget(String pageComponent) {
        String component = normalizeComponent(pageComponent);
        if (component.isEmpty()) {
            return null;
        }
        return codeTargets().values().stream()
                .filter(target -> component.equals(normalizeComponent(target.pageComponent())))
                .findFirst().orElse(null);
    }

    public static String normalizeComponent(String component) {
        return component == null ? "" : component.replaceFirst("^/?(?:src/)?views/", "")
                .replaceFirst("^/", "").replaceFirst("\\.vue$", "");
    }

    private Map<String, Target> codeTargets() {
        RequestMappingHandlerMapping mapping =
                context.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class);
        Map<String, Target> targets = new LinkedHashMap<>();
        mapping.getHandlerMethods().values().forEach(handler -> {
            if (AnnotatedElementUtils.hasAnnotation(handler.getBeanType(), RestController.class)) {
                register(targets, AnnotatedElementUtils.findMergedAnnotation(handler.getBeanType(), FieldAcl.class));
                register(targets, handler.getMethodAnnotation(FieldAcl.class));
            }
        });
        return targets;
    }

    private static void register(Map<String, Target> targets, FieldAcl annotation) {
        if (annotation == null || annotation.objectCode().isBlank()) {
            return;
        }
        String code = annotation.objectCode().trim();
        String label = annotation.label().isBlank() ? code : annotation.label();
        List<Field> fields = Arrays.stream(annotation.fields())
                .map(field -> new Field(field.code(), field.label(), field.type(), field.required())).toList();
        targets.merge(code, new Target(code, label, Source.CODE, fields, annotation.pageComponent()),
                (registered, candidate) -> registered.fields().isEmpty() ? candidate : registered);
    }

    public interface TargetProvider {
        List<Target> listTargets(Long tenantId);

        Target findTarget(Long tenantId, String objectCode);
    }

    public enum Source { CODE, LOWCODE }

    public record Target(String objectCode, String label, Source source, List<Field> fields, String pageComponent) {
        public Target(String objectCode, String label, Source source, List<Field> fields) {
            this(objectCode, label, source, fields, "");
        }
    }

    public record Field(String code, String label, String type, Boolean required) {
        public Field(String code, String label) {
            this(code, label, null, null);
        }
    }
}
