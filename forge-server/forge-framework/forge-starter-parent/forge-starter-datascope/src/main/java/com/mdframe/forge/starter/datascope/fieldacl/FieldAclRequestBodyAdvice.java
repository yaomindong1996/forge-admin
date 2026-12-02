package com.mdframe.forge.starter.datascope.fieldacl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import lombok.RequiredArgsConstructor;
import cn.hutool.core.util.StrUtil;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.lang.reflect.Type;
import java.util.Map;

/**
 * 写请求体剔除无编辑权限字段，防止改包写入敏感列。
 */
@RestControllerAdvice
@RequiredArgsConstructor
public class FieldAclRequestBodyAdvice extends RequestBodyAdviceAdapter {

    private final IFieldPermissionService fieldPermissionService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(MethodParameter methodParameter,
                            Type targetType,
                            Class<? extends HttpMessageConverter<?>> converterType) {
        return resolveObjectCode(methodParameter) != null;
    }

    @Override
    public Object afterBodyRead(Object body,
                                HttpInputMessage inputMessage,
                                MethodParameter parameter,
                                Type targetType,
                                Class<? extends HttpMessageConverter<?>> converterType) {
        String objectCode = resolveObjectCode(parameter);
        if (StrUtil.isBlank(objectCode) || body == null) {
            return body;
        }
        FieldAclDecision decision = fieldPermissionService.resolve(objectCode);
        if (body instanceof Map<?, ?> mapBody) {
            @SuppressWarnings("unchecked")
            Map<String, Object> casted = (Map<String, Object>) mapBody;
            FieldAclSupport.stripWriteMap(casted, decision);
            return casted;
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> asMap = objectMapper.convertValue(body, Map.class);
            FieldAclSupport.stripWriteMap(asMap, decision);
            return objectMapper.convertValue(asMap, body.getClass());
        } catch (Exception ignored) {
            return body;
        }
    }

    private String resolveObjectCode(MethodParameter parameter) {
        if (parameter == null) {
            return null;
        }
        FieldAcl methodAnn = parameter.getMethodAnnotation(FieldAcl.class);
        if (methodAnn != null && StrUtil.isNotBlank(methodAnn.objectCode())) {
            return methodAnn.objectCode().trim();
        }
        FieldAcl typeAnn = AnnotatedElementUtils.findMergedAnnotation(parameter.getContainingClass(), FieldAcl.class);
        if (typeAnn != null && StrUtil.isNotBlank(typeAnn.objectCode())) {
            return typeAnn.objectCode().trim();
        }
        return null;
    }
}
