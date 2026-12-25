package com.mdframe.forge.starter.auth.interceptor;

import cn.dev33.satoken.annotation.SaCheckOr;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import com.mdframe.forge.starter.apiconfig.domain.dto.ApiConfigInfo;
import com.mdframe.forge.starter.apiconfig.service.IApiConfigManager;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.auth.service.IPermissionService;
import com.mdframe.forge.starter.core.annotation.api.ApiPermissionIgnore;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * API接口权限拦截器
 * 基于数据库资源表配置的接口权限控制，支持通配符匹配
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiPermissionInterceptor implements HandlerInterceptor {

    private static final java.util.Set<String> PASSWORD_CHANGE_ALLOW_PATHS = java.util.Set.of(
            "/auth/userInfo",
            "/auth/changePassword",
            "/auth/logout",
            "/crypto/config",
            "/crypto/public-key",
            "/crypto/exchange"
    );

    private final IPermissionService permissionService;
    private final AuthProperties authProperties;
    private final IApiConfigManager apiConfigManager;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        boolean anonymousExempt = isAnonymousExempt(handlerMethod, request);
        boolean apiAnnotationExempt = anonymousExempt || hasApiPermissionIgnore(handlerMethod);
        if (!anonymousExempt) {
            enforcePasswordChange(request);
        }

        if (isApiPermissionDisabled()) {
            log.debug("API权限校验已禁用");
            return true;
        }
        if (isAnonymousApiConfig(request)) {
            log.debug("匿名访问接口: {}", request.getRequestURI());
            return true;
        }
        if (apiAnnotationExempt) {
            log.debug("注解豁免接口: {}", request.getRequestURI());
            return true;
        }
        return authorizeConfiguredOrDefault(stripContextPath(request), request.getMethod(), handlerMethod);
    }

    private boolean authorizeConfiguredOrDefault(String requestUri, String method, HandlerMethod handlerMethod) {
        if (permissionService.isApiPermissionConfigured(requestUri, method)) {
            return requireApiPermission(requestUri, method, handlerMethod);
        }
        if (hasSaAuthorizationAnnotation(handlerMethod)) {
            log.debug("接口未配置API权限资源，交由 Sa-Token 注解鉴权: {}", requestUri);
            return true;
        }
        if (permissionService.hasApiPermission(requestUri, method)) {
            log.debug("接口未配置API权限资源，但当前主体拥有通配授权: uri={}, method={}",
                    requestUri, method);
            return true;
        }
        log.warn("接口未配置API权限资源，默认拒绝: uri={}, method={}, handler={}",
                requestUri, method, handlerMethod.getMethod().getName());
        throw new NotPermissionException("接口未配置API权限资源: " + requestUri);
    }

    private boolean requireApiPermission(String requestUri, String method, HandlerMethod handlerMethod) {
        if (permissionService.hasApiPermission(requestUri, method)) {
            log.debug("接口权限校验通过: uri={}", requestUri);
            return true;
        }
        log.warn("接口权限校验失败: uri={}, method={}, handler={}",
                requestUri, method, handlerMethod.getMethod().getName());
        throw new NotPermissionException("无权限访问该接口: " + requestUri);
    }

    private boolean isAnonymousExempt(HandlerMethod handlerMethod, HttpServletRequest request) {
        SaIgnore anonymous = handlerMethod.getMethodAnnotation(SaIgnore.class);
        if (anonymous == null) {
            anonymous = handlerMethod.getBeanType().getAnnotation(SaIgnore.class);
        }
        return anonymous != null || request.getRequestURI().startsWith("/ws");
    }

    private boolean hasApiPermissionIgnore(HandlerMethod handlerMethod) {
        ApiPermissionIgnore apiPermissionIgnore = handlerMethod.getMethodAnnotation(ApiPermissionIgnore.class);
        if (apiPermissionIgnore == null) {
            apiPermissionIgnore = handlerMethod.getBeanType().getAnnotation(ApiPermissionIgnore.class);
        }
        return apiPermissionIgnore != null;
    }

    private boolean isApiPermissionDisabled() {
        return authProperties.getEnableApiPermission() == null || !authProperties.getEnableApiPermission();
    }

    private boolean isAnonymousApiConfig(HttpServletRequest request) {
        ApiConfigInfo apiConfig = apiConfigManager.getApiConfig(request.getRequestURI(), request.getMethod());
        return apiConfig != null && !apiConfig.getNeedAuth();
    }

    private String stripContextPath(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (StrUtil.isNotBlank(contextPath)) {
            requestUri = requestUri.substring(contextPath.length());
        }
        return requestUri;
    }

    private boolean hasSaAuthorizationAnnotation(HandlerMethod handlerMethod) {
        return hasAnnotation(handlerMethod, SaCheckPermission.class)
                || hasAnnotation(handlerMethod, SaCheckRole.class)
                || hasAnnotation(handlerMethod, SaCheckOr.class);
    }

    private boolean hasAnnotation(HandlerMethod handlerMethod, Class<? extends java.lang.annotation.Annotation> type) {
        return AnnotatedElementUtils.hasAnnotation(handlerMethod.getMethod(), type)
                || AnnotatedElementUtils.hasAnnotation(handlerMethod.getBeanType(), type);
    }

    private void enforcePasswordChange(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return;
        }
        if (!StpUtil.isLogin()) {
            return;
        }
        LoginUser loginUser = SessionHelper.getLoginUser();
        if (loginUser == null || !Boolean.TRUE.equals(loginUser.getForcePasswordChange())) {
            return;
        }

        String requestUri = stripContextPath(request);
        if (PASSWORD_CHANGE_ALLOW_PATHS.contains(requestUri)) {
            return;
        }

        log.warn("强制改密用户访问被拦截: userId={}, uri={}", loginUser.getUserId(), requestUri);
        throw new NotPermissionException(Boolean.TRUE.equals(loginUser.getPasswordExpired())
                ? "当前账号密码已过期，必须先修改密码"
                : "当前账号必须先修改初始密码");
    }
}
