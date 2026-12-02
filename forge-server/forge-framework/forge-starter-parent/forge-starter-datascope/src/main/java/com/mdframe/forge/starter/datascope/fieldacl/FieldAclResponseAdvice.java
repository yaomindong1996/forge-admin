package com.mdframe.forge.starter.datascope.fieldacl;

import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import lombok.RequiredArgsConstructor;
import cn.hutool.core.util.StrUtil;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * 对手写/codegen CRUD 响应按字段 ACL 做 HIDE/MASK。
 */
@RestControllerAdvice
@RequiredArgsConstructor
public class FieldAclResponseAdvice implements ResponseBodyAdvice<Object> {

    private final IFieldPermissionService fieldPermissionService;

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return resolveObjectCode(returnType) != null;
    }

    @Override
    public Object beforeBodyWrite(Object body,
                                  MethodParameter returnType,
                                  MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request,
                                  ServerHttpResponse response) {
        String objectCode = resolveObjectCode(returnType);
        if (StrUtil.isBlank(objectCode) || body == null) {
            return body;
        }
        FieldAclDecision decision = fieldPermissionService.resolve(objectCode);
        if (body instanceof RespInfo<?> respInfo) {
            Object data = respInfo.getData();
            if (data != null) {
                FieldAclSupport.applyReadBean(data, decision);
            }
            return respInfo;
        }
        return FieldAclSupport.applyReadBean(body, decision);
    }

    private String resolveObjectCode(MethodParameter returnType) {
        if (returnType == null) {
            return null;
        }
        FieldAcl methodAnn = returnType.getMethodAnnotation(FieldAcl.class);
        if (methodAnn != null && StrUtil.isNotBlank(methodAnn.objectCode())) {
            return methodAnn.objectCode().trim();
        }
        Class<?> containing = returnType.getContainingClass();
        FieldAcl typeAnn = AnnotatedElementUtils.findMergedAnnotation(containing, FieldAcl.class);
        if (typeAnn != null && StrUtil.isNotBlank(typeAnn.objectCode())) {
            return typeAnn.objectCode().trim();
        }
        return null;
    }
}
