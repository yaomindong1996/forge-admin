package com.mdframe.forge.starter.datascope.fieldacl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.starter.core.exception.BusinessException;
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
import java.util.Set;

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
        Set<String> blocked = decision.blockedWriteFields();
        if (blocked.isEmpty()) {
            return body;
        }
        try {
            Object payload = objectMapper.convertValue(body, Object.class);
            if (!FieldAclSupport.stripWritePayload(payload, blocked)) {
                return body;
            }
            return objectMapper.convertValue(payload, objectMapper.constructType(targetType));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, "无法校验本次请求的字段权限");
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
