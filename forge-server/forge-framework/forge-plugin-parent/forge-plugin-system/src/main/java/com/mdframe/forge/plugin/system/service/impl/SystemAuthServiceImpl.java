package com.mdframe.forge.plugin.system.service.impl;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mdframe.forge.plugin.system.auth.LoginCaptchaPolicy;
import com.mdframe.forge.plugin.system.auth.LoginCaptchaPolicyResolver;
import com.mdframe.forge.plugin.system.auth.LoginPasswordDecoder;
import com.mdframe.forge.plugin.system.auth.LoginPasswordEncryptionPolicy;
import com.mdframe.forge.plugin.system.auth.PasswordPolicySupport;
import com.mdframe.forge.plugin.system.auth.RecoveryChannelSupport;
import com.mdframe.forge.plugin.system.entity.*;
import com.mdframe.forge.plugin.system.mapper.*;
import com.mdframe.forge.plugin.system.service.IUserLoadService;
import com.mdframe.forge.plugin.system.service.IClientService;
import com.mdframe.forge.starter.cache.service.ICacheService;
import com.mdframe.forge.starter.config.config.LoginConfig;
import com.mdframe.forge.starter.config.service.ConfigManagerService;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.auth.domain.*;
import com.mdframe.forge.plugin.system.service.ISysOnlineUserService;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.auth.service.IAuthService;
import com.mdframe.forge.starter.auth.service.ICaptchaService;
import com.mdframe.forge.starter.auth.strategy.AuthStrategyFactory;
import com.mdframe.forge.starter.auth.strategy.IAuthStrategy;
import com.mdframe.forge.starter.auth.util.PasswordUtil;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import com.mdframe.forge.starter.core.enums.EnableStatus;

/**
 * 系统认证服务实现
 * 使用策略模式实现不同认证方式的灵活扩展
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemAuthServiceImpl implements IAuthService {

    private static final String DEFAULT_USER_CLIENT = "pc";
    private static final String SSO_TICKET_CACHE_KEY = "auth:sso:ticket:";
    private static final String CLIENT_AUTHENTICATION_FAILED = "客户端认证失败";
    private static final long SSO_TICKET_EXPIRE_SECONDS = 60L;

    private final SysUserMapper userMapper;
    private final ICaptchaService captchaService;
    private final AuthStrategyFactory authStrategyFactory;
    private final IUserLoadService userLoadService;  // 委托给用户加载服务
    private final ISysOnlineUserService onlineUserService;
    private final AuthProperties authProperties;
    private final ConfigManagerService configManagerService;
    private final IClientService clientService;
    private final ICacheService cacheService;
    private final LoginCaptchaPolicyResolver captchaPolicyResolver;
    private final LoginPasswordEncryptionPolicy passwordEncryptionPolicy;
    private final SysTenantMapper tenantMapper;
    private final RecoveryChannelSupport recoveryChannelSupport;
    private final LoginPasswordDecoder loginPasswordDecoder;
    private final PasswordPolicySupport passwordPolicySupport;

    // ==================== 核心认证方法 ====================

    @Override
    public LoginResult login(LoginRequest request) {
        if (StrUtil.isBlank(request.getAuthType())) {
            request.setAuthType("password");
        }
        
        if (StrUtil.isBlank(request.getUserClient())) {
            request.setUserClient(DEFAULT_USER_CLIENT);
        }
        
        SysClient client = validateAndLoadClient(
            request.getUserClient(),
            request.getAppId(),
            request.getAppSecret()
        );

        IAuthStrategy strategy = authStrategyFactory.getStrategy(
                request.getAuthType(),
                request.getUserClient()
        );

        log.info("开始认证: authType={}, userClient={}, strategy={}",
                request.getAuthType(),
                request.getUserClient(),
                strategy.getClass().getSimpleName());

        LoginUser loginUser = strategy.authenticate(request);

        // 校验用户是否允许从当前客户端登录
        validateUserClientAccess(loginUser, request.getUserClient());

        return issueTokenForUser(loginUser, client, request.getUserClient());
    }

    /**
     * 处理同一账号登录策略
     *
     * @param userId 用户ID
     * @param client 客户端配置
     * @param userClient 客户端编码
     */
    private void handleSameAccountLogin(Long userId, SysClient client, String userClient) {
        if (!authProperties.getEnableOnlineUserManagement()) {
            return;
        }

        if (Boolean.TRUE.equals(client.getConcurrentLogin())) {
            log.debug("客户端允许并发登录: userId={}, client={}", userId, client.getClientCode());
            return;
        }

        List<String> sameClientTokens = getUserTokensByClient(userId, userClient);
        String strategy = authProperties.getSameAccountLoginStrategy();
        
        switch (strategy) {
            case "allow_concurrent":
                log.debug("允许同一账号并发登录: userId={}", userId);
                break;
                
            case "replace_old":
                try {
                    kickoutUserTokens(sameClientTokens);
                    log.info("同一账号新登录踢出旧登录: userId={}, client={}", userId, userClient);
                } catch (Exception e) {
                    log.error("踢出旧会话失败: userId={}", userId, e);
                }
                break;
                
            case "reject_new":
                if (CollUtil.isNotEmpty(sameClientTokens)) {
                    throw new RuntimeException("该账号已在当前客户端登录,请先退出后再登录");
                }
                log.info("同一账号拒绝新登录: userId={}, client={}", userId, userClient);
                break;
                
            default:
                log.warn("未知的同一账号登录策略: {}", strategy);
        }
    }

    @Override
    public SsoTicketResult createSsoTicket(SsoTicketRequest request) {
        LoginUser currentUser = SessionHelper.getLoginUser();
        if (currentUser == null) {
            throw new RuntimeException("未登录");
        }

        if (request == null || StrUtil.isBlank(request.getTargetClient())) {
            throw new RuntimeException("目标客户端不能为空");
        }

        SysClient targetClient = validateSsoTargetClient(request.getTargetClient());
        // 密码登录会校验 allowedClients；SSO 出票是另一条登录入口，不能绕过客户端限制。
        validateUserClientAccess(currentUser, targetClient.getClientCode());
        String redirectPath = normalizeRedirectPath(request.getRedirectPath());
        String ticket = newSsoTicket();

        SsoTicketPayload payload = new SsoTicketPayload();
        payload.setTicket(ticket);
        payload.setSourceToken(StpUtil.getTokenValue());
        payload.setSourceClient(StrUtil.blankToDefault(currentUser.getUserClient(), DEFAULT_USER_CLIENT));
        payload.setTargetClient(targetClient.getClientCode());
        payload.setUserId(currentUser.getUserId());
        payload.setUsername(currentUser.getUsername());
        payload.setTenantId(currentUser.getTenantId());
        payload.setRedirectPath(redirectPath);
        payload.setIssuedAt(System.currentTimeMillis());

        cacheService.set(buildSsoTicketCacheKey(ticket), payload, SSO_TICKET_EXPIRE_SECONDS, TimeUnit.SECONDS);

        log.info("生成SSO票据成功: userId={}, sourceClient={}, targetClient={}, redirectPath={}",
                currentUser.getUserId(), payload.getSourceClient(), targetClient.getClientCode(), redirectPath);

        return SsoTicketResult.builder()
                .ticket(ticket)
                .expiresIn(SSO_TICKET_EXPIRE_SECONDS)
                .targetClient(targetClient.getClientCode())
                .redirectPath(redirectPath)
                .build();
    }

    @Override
    public LoginResult exchangeSsoTicket(SsoExchangeRequest request) {
        if (request == null || StrUtil.isBlank(request.getTicket())) {
            throw new RuntimeException("SSO票据不能为空");
        }

        String cacheKey = buildSsoTicketCacheKey(request.getTicket().trim());
        SsoTicketPayload payload = cacheService.get(cacheKey, SsoTicketPayload.class);
        if (payload == null) {
            throw new RuntimeException("SSO票据不存在或已过期");
        }
        if (!cacheService.delete(cacheKey)) {
            throw new RuntimeException("SSO票据已失效或已使用");
        }

        validateSsoSourceSession(payload);

        SysClient targetClient = validateSsoTargetClient(payload.getTargetClient());
        LoginUser loginUser = rebuildSsoLoginUser(payload);
        // 换票才真正签发目标客户端会话，限制以换票时的库内授权为准。
        validateUserClientAccess(loginUser, payload.getTargetClient());

        log.info("开始SSO票据交换: userId={}, sourceClient={}, targetClient={}, redirectPath={}",
                payload.getUserId(), payload.getSourceClient(), payload.getTargetClient(), payload.getRedirectPath());

        return issueTokenForUser(loginUser, targetClient, payload.getTargetClient());
    }

    SysClient validateAndLoadClient(String userClient, String appId, String appSecret) {
        SysClient client = loadEnabledClient(userClient);

        boolean requiresSecret = requiresClientSecret(client, userClient);

        if (StrUtil.isBlank(appId)) {
            throw new RuntimeException(CLIENT_AUTHENTICATION_FAILED);
        }

        if (!Objects.equals(client.getAppId(), appId)) {
            log.warn("客户端AppId不匹配: client={}", userClient);
            throw new RuntimeException(CLIENT_AUTHENTICATION_FAILED);
        }

        if (requiresSecret) {
            if (StrUtil.isBlank(appSecret)) {
                throw new RuntimeException(CLIENT_AUTHENTICATION_FAILED);
            }

            if (!clientService.validateAppSecret(client, appSecret)) {
                log.warn("客户端AppSecret不匹配: client={}", userClient);
                throw new RuntimeException(CLIENT_AUTHENTICATION_FAILED);
            }
        }

        log.info("客户端验证通过: client={}", userClient);
        return client;
    }

    /**
     * 校验用户是否允许从当前客户端登录。
     * allowedClients 为空表示不限制（默认所有客户端均可登录）。
     */
    private void validateUserClientAccess(LoginUser loginUser, String userClient) {
        if (loginUser == null || loginUser.getUserId() == null) {
            return;
        }
        String resolvedClient = StrUtil.blankToDefault(userClient, DEFAULT_USER_CLIENT);
        // sys_user.tenant_id 是用户归属租户，会话 tenantId 是当前工作区。按工作区查主键会落空，
        // 落空又被当成「未配置限制」放行，多工作区账号因此能登录或 SSO 到未授权客户端。
        SysUser user = TenantContextHolder.executeIgnore(() -> userMapper.selectById(loginUser.getUserId()));
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        if (!isClientAllowed(user.getAllowedClients(), resolvedClient)) {
            log.warn("用户不允许从当前客户端登录: userId={}, client={}", loginUser.getUserId(), resolvedClient);
            throw new RuntimeException("该账号未授权此客户端登录权限");
        }
    }

    public static boolean isClientAllowed(String allowedClients, String clientCode) {
        if (StrUtil.isBlank(allowedClients)) {
            return true;
        }
        List<String> allowed = Arrays.stream(allowedClients.split(","))
                .map(String::trim).filter(StrUtil::isNotBlank).toList();
        return allowed.isEmpty() || allowed.contains(clientCode);
    }

    private SysClient loadEnabledClient(String userClient) {
        String clientCode = StrUtil.blankToDefault(userClient, DEFAULT_USER_CLIENT);
        SysClient client = clientService.getByCode(clientCode);
        if (client == null) {
            log.warn("客户端不存在或不可用: client={}", clientCode);
            throw new RuntimeException(CLIENT_AUTHENTICATION_FAILED);
        }
        if (!EnableStatus.ENABLED.matches(client.getStatus())) {
            log.warn("客户端不存在或不可用: client={}", clientCode);
            throw new RuntimeException(CLIENT_AUTHENTICATION_FAILED);
        }
        return client;
    }

    SysClient validateSsoTargetClient(String clientCode) {
        SysClient client = loadEnabledClient(clientCode);
        if (requiresClientSecret(client, clientCode)) {
            log.warn("SSO目标客户端不允许使用机密认证方式: client={}", clientCode);
            throw new RuntimeException("目标客户端不支持SSO");
        }
        return client;
    }

    private boolean requiresClientSecret(SysClient client, String clientCode) {
        try {
            return clientService.requiresAppSecret(client);
        } catch (IllegalArgumentException exception) {
            log.error("客户端认证方式配置无效: client={}", clientCode);
            throw new RuntimeException(CLIENT_AUTHENTICATION_FAILED);
        }
    }
    
    private SaLoginParameter buildLoginParameter(SysClient client, String device) {
        SaLoginParameter parameter = new SaLoginParameter().setDevice(device);
        if (client.getTokenTimeout() != null) {
            parameter.setTimeout(client.getTokenTimeout());
        }
        if (client.getTokenActivityTimeout() != null) {
            parameter.setActiveTimeout(client.getTokenActivityTimeout());
        }
        if (client.getConcurrentLogin() != null) {
            parameter.setIsConcurrent(client.getConcurrentLogin());
        }
        if (client.getShareToken() != null) {
            parameter.setIsShare(client.getShareToken());
        }
        log.debug("应用客户端Token配置: client={}, timeout={}s, concurrent={}",
            client.getClientCode(), client.getTokenTimeout(), client.getConcurrentLogin());
        return parameter;
    }

    private LoginResult issueTokenForUser(LoginUser loginUser, SysClient client, String userClient) {
        String resolvedClient = StrUtil.blankToDefault(userClient, DEFAULT_USER_CLIENT);
        if (loginUser.getTenantId() == null) {
            throw new IllegalStateException("登录用户缺少租户信息");
        }
        executeWithRequiredTenant(loginUser.getTenantId(),
                () -> handleSameAccountLogin(loginUser.getUserId(), client, resolvedClient));
        loginUser.setLoginTime(System.currentTimeMillis());
        loginUser.setUserClient(resolvedClient);

        StpUtil.login(loginUser.getUserId(), buildLoginParameter(client, resolvedClient));
        SessionHelper.setLoginUser(loginUser);
        try {
            onlineUserService.addOnlineUser(StpUtil.getTokenValue(), loginUser.getUserId());
        } catch (Exception e) {
            log.error("记录在线用户失败: userId={}, client={}", loginUser.getUserId(), resolvedClient, e);
        }

        log.info("用户登录成功: username={}, userId={}, client={}, tokenTimeout={}s",
                loginUser.getUsername(),
                loginUser.getUserId(),
                resolvedClient,
                client.getTokenTimeout());

        return buildLoginResult(loginUser);
    }

    @Override
    public void logout() {
        // Sa-Token logout 会触发登出监听器并清理 token session。
        // 不要提前清空 Session，否则登录日志监听器无法读取 LoginUser。
        StpUtil.logout();
    }

    // ==================== 用户信息加载（委托给UserLoadService） ====================

    @Override
    public LoginUser loadUserByUsername(String username, Long tenantId) {
        return userLoadService.loadUserByUsername(username, tenantId);
    }

    @Override
    public LoginUser loadUserByUsername(String username, Long tenantId, Long preferredActiveOrgId) {
        return userLoadService.loadUserByUsername(username, tenantId, preferredActiveOrgId);
    }

    @Override
    public LoginUser loadUserByPhone(String phone, Long tenantId) {
        return userLoadService.loadUserByPhone(phone, tenantId);
    }

    @Override
    public LoginUser loadUserByEmail(String email, Long tenantId) {
        return userLoadService.loadUserByEmail(email, tenantId);
    }

    @Override
    public LoginUser loadUserByUserId(Long userId, Long tenantId) {
        return userLoadService.loadUserByUserId(userId, tenantId);
    }

    @Override
    public LoginUser loadUserByUserId(Long userId, Long tenantId, Long preferredActiveOrgId) {
        return userLoadService.loadUserByUserId(userId, tenantId, preferredActiveOrgId);
    }

    @Override
    public boolean matchPassword(String rawPassword, String encodedPassword) {
        return userLoadService.matchPassword(rawPassword, encodedPassword);
    }

    @Override
    public boolean validateCode(String codeKey, String code) {
        return userLoadService.validateCode(codeKey, code);
    }

    @Override
    public boolean validatePhoneCode(String phone, String code) {
        return userLoadService.validatePhoneCode(phone, code);
    }

    // ==================== 用户注册相关 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginUser register(RegisterRequest request) {
        LoginConfig loginConfig = configManagerService.getLoginConfig();
        if (loginConfig == null || !Boolean.TRUE.equals(loginConfig.getEnableRegister())) {
            throw new BusinessException("系统未开放注册");
        }

        // 1. 参数校验
        validateRegisterRequest(request);
        
        // 2. 验证验证码
        if (!captchaService.validateAndDelete(request.getCodeKey(), request.getCode())) {
            throw new RuntimeException("验证码错误或已过期");
        }
        
        // 3. 检查用户名是否已存在
        if (checkUsernameExists(request.getUsername(), request.getTenantId())) {
            throw new RuntimeException("用户名已存在");
        }
        
        // 4. 加密密码
        String encodedPassword = PasswordUtil.encrypt(request.getPassword());
        
        // 5. 保存用户信息
        LoginUser loginUser = saveUser(request, encodedPassword);
        
        log.info("用户注册成功: username={}", request.getUsername());
        return loginUser;
    }

    // ==================== 密码管理 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changePassword(String oldPassword, String newPassword) {
        // 1. 获取当前用户
        LoginUser loginUser = SessionHelper.getLoginUser();
        if (loginUser == null) {
            throw new BusinessException(401, "未登录");
        }
        
        // 2. 验证旧密码
        String currentPassword = userLoadService.getUserPassword(loginUser.getUserId());
        if (!matchPassword(oldPassword, currentPassword)) {
            throw new BusinessException(400, "旧密码错误");
        }
        
        // 3. 密码策略：复杂度 + 不得与当前/历史密码相同
        passwordPolicySupport.validateComplexity(newPassword);
        passwordPolicySupport.validateNotReused(loginUser.getUserId(), newPassword);

        // 4. 加密并写入新密码（同时记录密码历史）
        String encodedPassword = PasswordUtil.encrypt(newPassword);
        boolean success = passwordPolicySupport.changeCredential(loginUser.getUserId(), encodedPassword, false);
        
        if (success) {
            loginUser.setForcePasswordChange(false);
            loginUser.setPasswordExpired(false);
            SessionHelper.setLoginUser(loginUser);
            log.info("用户修改密码成功: userId={}", loginUser.getUserId());
        }
        
        return success;
    }

    @Override
    public void sendResetPasswordCode(SendResetPasswordCodeRequest request) {
        if (request == null || StrUtil.isBlank(request.getAccount())) {
            throw new BusinessException("账号不能为空");
        }
        if (recoveryChannelSupport.enabledChannels().isEmpty()) {
            throw new BusinessException("未启用找回密码通道");
        }
        String channel = StrUtil.trim(request.getChannel());
        String account = StrUtil.trim(request.getAccount());
        recoveryChannelSupport.requireChannel(channel);

        String intervalKey = "auth:reset:interval:" + channel + ":" + account;
        if (cacheService.get(intervalKey) != null) {
            throw new BusinessException("发送过于频繁，请稍后再试");
        }
        cacheService.set(intervalKey, "1", Duration.ofSeconds(60));

        SysUser user = findUserByRecoveryAccount(channel, account, request.getTenantId());
        if (user == null) {
            log.info("找回密码发码跳过：账号未匹配到用户, channel={}", channel);
            return;
        }
        if (RecoveryChannelSupport.CHANNEL_SMS.equals(channel)) {
            captchaService.sendSmsCaptcha(account);
            return;
        }
        captchaService.sendEmailCaptcha(account);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resetPassword(ResetPasswordRequest request) {
        if (request == null || StrUtil.hasBlank(request.getAccount(), request.getCode(), request.getNewPassword())) {
            throw new BusinessException("参数不完整");
        }
        if (recoveryChannelSupport.enabledChannels().isEmpty()) {
            throw new BusinessException("未启用找回密码通道");
        }
        String channel = StrUtil.trim(request.getChannel());
        String account = StrUtil.trim(request.getAccount());
        String code = StrUtil.trim(request.getCode());
        recoveryChannelSupport.requireChannel(channel);

        // 复杂度与账号无关，先于验证码校验，避免弱密码白白消耗验证码
        String newPassword = loginPasswordDecoder.decode(request.getNewPassword());
        passwordPolicySupport.validateComplexity(newPassword);

        boolean codeValid = RecoveryChannelSupport.CHANNEL_SMS.equals(channel)
                ? captchaService.validateAndDeleteSmsCaptcha(account, code)
                : captchaService.validateAndDeleteEmailCaptcha(account, code);
        SysUser user = findUserByRecoveryAccount(channel, account, request.getTenantId());
        if (!codeValid || user == null || user.getId() == null) {
            throw new BusinessException("验证码错误或已过期");
        }

        // 历史比对会暴露密码是否命中，必须放在验证码通过之后
        passwordPolicySupport.validateNotReused(user.getId(), newPassword);
        String encodedPassword = PasswordUtil.encrypt(newPassword);
        boolean success = passwordPolicySupport.changeCredential(user.getId(), encodedPassword, false);
        if (success) {
            log.info("用户重置密码成功: userId={}, channel={}", user.getId(), channel);
        }
        return success;
    }

    private SysUser findUserByRecoveryAccount(String channel, String account, Long tenantId) {
        return TenantContextHolder.executeIgnore(() -> {
            if (RecoveryChannelSupport.CHANNEL_SMS.equals(channel)) {
                return userMapper.selectByPhoneForLogin(account, tenantId);
            }
            return userMapper.selectByEmailForLogin(account, tenantId);
        });
    }

    // ==================== 验证码和Token管理 ====================

    @Override
    public CaptchaResult getCaptcha() {
        // 生成图形验证码
        return captchaService.generateGraphicCaptcha();
    }

    @Override
    public SliderCaptchaResult getSliderCaptcha() {
        // 生成滑块验证码
        return captchaService.generateSliderCaptcha();
    }

    @Override
    public SmsCaptchaResult sendSmsCaptcha(String phone) {
        // 发送短信验证码
        return captchaService.sendSmsCaptcha(phone);
    }

    @Override
    public LoginConfigResult getLoginConfig() {
        return getLoginConfig(LoginCaptchaPolicyResolver.DEFAULT_USER_CLIENT);
    }

    @Override
    public LoginConfigResult getLoginConfig(String userClient) {
        return getLoginConfig(userClient, null);
    }

    @Override
    public LoginConfigResult getLoginConfig(String userClient, Long tenantId) {
        // 从配置中心获取全局登录配置，并叠加客户端覆盖项
        LoginConfig config = configManagerService.getLoginConfig();
        if (config == null) {
            config = new LoginConfig();
        }

        LoginCaptchaPolicy captchaPolicy = captchaPolicyResolver.resolve(userClient);
        SysTenant tenant = selectLoginTenantConfig(tenantId);

        return LoginConfigResult.builder()
                .enablePasswordEncryption(passwordEncryptionPolicy.isEnabled(config))
                .enableCaptcha(captchaPolicy.getEnableCaptcha())
                .captchaType(captchaPolicy.getCaptchaType())
                .userClient(captchaPolicy.getUserClient())
                .captchaTypeSource(captchaPolicy.getCaptchaTypeSource())
                .globalCaptchaType(captchaPolicy.getGlobalCaptchaType())
                .clientCaptchaType(captchaPolicy.getClientCaptchaType())
                .enableRememberMe(config.getEnableRememberMe())
                .enableLoginLog(config.getEnableLoginLog())
                .enableIpLimit(config.getEnableIpLimit())
                .enableRegister(Boolean.TRUE.equals(config.getEnableRegister()))
                .resetPasswordChannels(recoveryChannelSupport.enabledChannels())
                .tenantId(tenant == null ? null : tenant.getId())
                .tenantName(tenant == null ? null : tenant.getTenantName())
                .browserIcon(tenant == null ? null : tenant.getBrowserIcon())
                .browserTitle(tenant == null ? null : tenant.getBrowserTitle())
                .systemName(tenant == null ? null : tenant.getSystemName())
                .systemLogo(tenant == null ? null : tenant.getSystemLogo())
                .systemIntro(tenant == null ? null : tenant.getSystemIntro())
                .copyrightInfo(tenant == null ? null : tenant.getCopyrightInfo())
                .systemLayout(tenant == null ? null : tenant.getSystemLayout())
                .systemTheme(tenant == null ? null : tenant.getSystemTheme())
                .themeConfig(tenant == null ? null : tenant.getThemeConfig())
                .groupQrcodeEnabled(captchaPolicy.getGroupQrcodeEnabled())
                .groupQrcodeImage(config.getGroupQrcodeImage())
                .groupQrcodeName(config.getGroupQrcodeName())
                .groupQrcodeHint(config.getGroupQrcodeHint())
                .groupQrcodeBoardUrl(config.getGroupQrcodeBoardUrl())
                .build();
    }

    @Override
    public List<LoginTenantOption> listLoginTenantOptions() {
        return TenantContextHolder.executeIgnore(() ->
                tenantMapper.selectList(new LambdaQueryWrapper<SysTenant>()
                                .eq(SysTenant::getTenantStatus, 1)
                                .orderByAsc(SysTenant::getId)
                                .select(SysTenant::getId, SysTenant::getTenantName,
                                        SysTenant::getSystemName, SysTenant::getBrowserTitle))
                        .stream()
                        .map(tenant -> LoginTenantOption.builder()
                                .tenantId(tenant.getId())
                                .tenantName(tenant.getTenantName())
                                .systemName(tenant.getSystemName())
                                .browserTitle(tenant.getBrowserTitle())
                                .build())
                        .toList());
    }

    @Override
    public LoginResult refreshToken() {
        // 1. 检查是否登录
        if (!StpUtil.isLogin()) {
            throw new RuntimeException("未登录");
        }
        
        // 2. 获取当前用户
        LoginUser loginUser = SessionHelper.getLoginUser();
        if (loginUser == null) {
            throw new RuntimeException("用户信息不存在");
        }
        
        // 3. 刷新Token（Sa-Token会自动延长过期时间）
        StpUtil.renewTimeout(StpUtil.getTokenTimeout());
        
        // 4. 构建返回结果
        return buildLoginResult(loginUser);
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 校验注册请求参数
     */
    private void validateRegisterRequest(RegisterRequest request) {
        if (StrUtil.isBlank(request.getUsername())) {
            throw new RuntimeException("用户名不能为空");
        }
        if (StrUtil.isBlank(request.getPassword())) {
            throw new RuntimeException("密码不能为空");
        }
        if (StrUtil.isBlank(request.getCode()) || StrUtil.isBlank(request.getCodeKey())) {
            throw new RuntimeException("验证码不能为空");
        }
        passwordPolicySupport.validateComplexity(request.getPassword());
    }

    /**
     * 检查用户名是否已存在
     */
    private boolean checkUsernameExists(String username, Long tenantId) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, username);
        if (tenantId != null) {
            wrapper.eq(SysUser::getTenantId, tenantId);
        }
        return userMapper.selectCount(wrapper) > 0;
    }

    /**
     * 保存用户
     */
    @Transactional(rollbackFor = Exception.class)
    protected LoginUser saveUser(RegisterRequest request, String encodedPassword) {
        // 1. 构建用户实体
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(encodedPassword);
        user.setRealName(request.getRealName());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setTenantId(request.getTenantId());
        user.setUserType(2); // 普通用户
        user.setUserStatus(EnableStatus.ENABLED.getCode()); // 正常
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        
        // 2. 保存用户
        userMapper.insert(user);
        
        // 3. 构建返回结果
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setRealName(user.getRealName());
        loginUser.setPhone(user.getPhone());
        loginUser.setEmail(user.getEmail());
        loginUser.setTenantId(user.getTenantId());
        loginUser.setUserType(user.getUserType());
        loginUser.setUserStatus(user.getUserStatus());
        
        return loginUser;
    }

    /**
     * 构建登录结果
     */
    private LoginResult buildLoginResult(LoginUser loginUser) {
        String token = StpUtil.getTokenValue();
        long tokenTimeout = StpUtil.getTokenTimeout();
        
        return LoginResult.builder()
                .accessToken(token)
                .expiresIn(tokenTimeout)
                .tokenType("Bearer")
                .userInfo(loginUser)
                .forcePasswordChange(Boolean.TRUE.equals(loginUser.getForcePasswordChange()))
                .build();
    }

    private String buildSsoTicketCacheKey(String ticket) {
        return SSO_TICKET_CACHE_KEY + ticket;
    }

    private String normalizeRedirectPath(String redirectPath) {
        if (StrUtil.isBlank(redirectPath)) {
            return "/";
        }

        String normalized = redirectPath.trim();
        if (normalized.contains("://") || normalized.startsWith("//")) {
            throw new RuntimeException("跳转路径不合法");
        }
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        return normalized;
    }

    private void validateSsoSourceSession(SsoTicketPayload payload) {
        if (StrUtil.isBlank(payload.getSourceToken())) {
            throw new RuntimeException("SSO票据来源会话无效");
        }

        try {
            SaSession sourceSession = StpUtil.getTokenSessionByToken(payload.getSourceToken());
            Object loginUserObj = sourceSession == null ? null : sourceSession.get("loginUser");
            if (!(loginUserObj instanceof LoginUser sourceUser)
                    || !Objects.equals(sourceUser.getUserId(), payload.getUserId())) {
                throw new RuntimeException("SSO票据来源会话已失效");
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("SSO票据来源会话已失效", e);
        }
    }

    private LoginUser rebuildSsoLoginUser(SsoTicketPayload payload) {
        SysUser user = userMapper.selectById(payload.getUserId());
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        if (!EnableStatus.ENABLED.matches(user.getUserStatus())) {
            throw new RuntimeException("用户已被禁用或锁定");
        }

        // 用户名只在归属租户内唯一。票据已经带了用户主键，再按用户名和工作区租户重查时，
        // selectByUsernameForLogin 会把该工作区的同名账号排在前面，换票就会登成另一个人。
        LoginUser loginUser = loadUserByUserId(payload.getUserId(), payload.getTenantId());
        if (loginUser == null || !Objects.equals(loginUser.getUserId(), payload.getUserId())) {
            throw new RuntimeException("SSO票据用户无效");
        }
        loginUser.setUserClient(payload.getTargetClient());
        return loginUser;
    }

    private List<String> getUserTokensByClient(Long userId, String userClient) {
        String resolvedClient = StrUtil.blankToDefault(userClient, DEFAULT_USER_CLIENT);
        return onlineUserService.getUserTokens(userId).stream()
                .filter(token -> isTokenBelongsToClient(token, resolvedClient))
                .toList();
    }

    /**
     * 解析登录页品牌/主题租户：
     * 1) 显式 tenantId → 启用中的该租户；
     * 2) 未传时优先 id=1（若仍存在且启用）；
     * 3) 否则取当前启用中 id 最小的租户；
     * 4) 都没有则返回 null，前端继续用内置默认主色。
     */
    private SysTenant selectLoginTenantConfig(Long tenantId) {
        return TenantContextHolder.executeIgnore(() -> {
            if (tenantId != null) {
                return selectEnabledTenantById(tenantId);
            }
            SysTenant preferred = selectEnabledTenantById(1L);
            if (preferred != null) {
                return preferred;
            }
            return tenantMapper.selectOne(new LambdaQueryWrapper<SysTenant>()
                    .eq(SysTenant::getTenantStatus, EnableStatus.ENABLED.getCode())
                    .orderByAsc(SysTenant::getId)
                    .last("LIMIT 1"));
        });
    }

    private SysTenant selectEnabledTenantById(Long tenantId) {
        if (tenantId == null) {
            return null;
        }
        return tenantMapper.selectOne(new LambdaQueryWrapper<SysTenant>()
                .eq(SysTenant::getId, tenantId)
                .eq(SysTenant::getTenantStatus, EnableStatus.ENABLED.getCode())
                .last("LIMIT 1"));
    }

    private boolean isTokenBelongsToClient(String token, String userClient) {
        try {
            SaSession tokenSession = StpUtil.getTokenSessionByToken(token);
            Object loginUserObj = tokenSession == null ? null : tokenSession.get("loginUser");
            if (!(loginUserObj instanceof LoginUser loginUser)) {
                return false;
            }
            return resolvedClientEquals(loginUser.getUserClient(), userClient);
        } catch (Exception e) {
            log.warn("过滤客户端会话失败: client={}", userClient, e);
            return false;
        }
    }

    private boolean resolvedClientEquals(String actualClient, String expectedClient) {
        return StrUtil.blankToDefault(actualClient, DEFAULT_USER_CLIENT)
                .equals(StrUtil.blankToDefault(expectedClient, DEFAULT_USER_CLIENT));
    }

    private void kickoutUserTokens(List<String> tokenValues) {
        if (CollUtil.isEmpty(tokenValues)) {
            return;
        }
        tokenValues.forEach(onlineUserService::kickoutUser);
    }

    private static String newSsoTicket() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private void executeWithRequiredTenant(Long tenantId, Runnable action) {
        Boolean previousIgnore = TenantContextHolder.getIgnoreValue();
        try {
            TenantContextHolder.setIgnore(false);
            TenantContextHolder.executeWithTenant(tenantId, action);
        } finally {
            if (previousIgnore == null) {
                TenantContextHolder.clearIgnore();
            } else {
                TenantContextHolder.setIgnore(previousIgnore);
            }
        }
    }

    @Override
    public LoginUser refreshLoginUser(LoginUser loginUser) {
        if (loginUser == null || loginUser.getUserId() == null) {
            return loginUser;
        }
        SysUser user = userMapper.selectById(loginUser.getUserId());
        if (user != null) {
            loginUser.setUsername(user.getUsername());
            loginUser.setRealName(user.getRealName());
            loginUser.setPhone(user.getPhone());
            loginUser.setEmail(user.getEmail());
            loginUser.setAvatar(user.getAvatar());
            loginUser.setCreateTime(user.getCreateTime());
        }
        return loginUser;
    }
}
