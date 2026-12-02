package com.mdframe.forge.starter.datascope.fieldacl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 对手写/codegen CRUD 响应按字段 ACL 做 HIDE/MASK。
 */
@RestControllerAdvice
@RequiredArgsConstructor
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class FieldAclResponseAdvice implements ResponseBodyAdvice<Object> {

    private final IFieldPermissionService fieldPermissionService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return resolveBinding(returnType) != null;
    }

    @Override
    public Object beforeBodyWrite(Object body,
                                  MethodParameter returnType,
                                  MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request,
                                  ServerHttpResponse response) {
        FieldAcl binding = resolveBinding(returnType);
        if (binding == null || body == null) {
            return body;
        }
        FieldAclDecision decision = fieldPermissionService.resolve(binding.objectCode());
        if (decision.getHiddenFields().isEmpty() && decision.getMaskedFields().isEmpty()) {
            return body;
        }
        if (body instanceof RespInfo<?> respInfo) {
            Object projected = project(respInfo.getData(), decision, binding);
            RespInfo<Object> secured = RespInfo.build(respInfo.getCode(), respInfo.getMessage(), projected);
            secured.setTimestamp(respInfo.getTimestamp());
            return secured;
        }
        return project(body, decision, binding);
    }

    private Object project(Object data, FieldAclDecision decision, FieldAcl binding) {
        if (data == null) {
            return null;
        }
        Map<String, List<String>> aliases = new LinkedHashMap<>();
        for (FieldAcl.Field field : binding.fields()) {
            aliases.put(field.code(), List.of(field.aliases()));
        }
        Object payload = objectMapper.convertValue(data, Object.class);
        FieldAclSupport.applyReadPayload(payload, decision, aliases);
        return payload;
    }

    private FieldAcl resolveBinding(MethodParameter returnType) {
        FieldAcl method = returnType.getMethodAnnotation(FieldAcl.class);
        if (method != null && !method.objectCode().isBlank()) {
            return method;
        }
        FieldAcl type = AnnotatedElementUtils.findMergedAnnotation(returnType.getContainingClass(), FieldAcl.class);
        return type != null && !type.objectCode().isBlank() ? type : null;
    }
}
