package com.mdframe.forge.starter.config.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 安全配置
 */
@Data
public class SecurityConfig {

    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer";

    /**
     * Sa-Token配置
     */
    private SaTokenConfig saToken = new SaTokenConfig();

    /**
     * 密码策略配置
     */
    private PasswordPolicyConfig passwordPolicy = new PasswordPolicyConfig();

    /**
     * Sa-Token配置
     */
    @Data
    public static class SaTokenConfig {
        /**
         * token有效期（秒）
         */
        private Long timeout = 2592000L;

        /**
         * 第二次无操作后token过期时间（秒）
         */
        private Long activityTimeout = -1L;

        /**
         * 是否允许同一账号并发登录
         */
        private Boolean isConcurrent = false;

        /**
         * 在多人登录同一账号时，是否共用一个token
         */
        private Boolean isShare = false;

        /**
         * 是否尝试从请求中读取token
         */
        private Boolean isReadBody = true;

        /**
         * 系统会话始终从认证请求头读取凭证。
         */
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        private final Boolean isReadHeader = true;

        /**
         * 是否尝试从cookie中读取token
         */
        private Boolean isReadCookie = false;

        /**
         * 系统会话的认证方案。
         */
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        private final String tokenPrefix = BEARER_PREFIX;

        /**
         * 系统客户端使用的认证请求头。
         */
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        private final String tokenName = AUTHORIZATION_HEADER;
    }

    /**
     * 密码策略配置
     */
    @Data
    public static class PasswordPolicyConfig {
        /**
         * 最小密码长度
         */
        private Integer minLength = 8;

        /**
         * 是否包含大写字母
         */
        private Boolean requireUppercase = true;

        /**
         * 是否包含小写字母
         */
        private Boolean requireLowercase = true;

        /**
         * 是否包含数字
         */
        private Boolean requireNumbers = true;

        /**
         * 是否包含特殊字符
         */
        private Boolean requireSpecialChars = false;

        /**
         * 是否启用密码过期。默认关闭：升级后不会因为历史账号的密码年龄而突然要求全员改密，
         * 由管理员在配置页主动开启。
         */
        private Boolean expireEnabled = false;

        /**
         * 密码过期天数（仅在启用密码过期时生效）
         */
        private Integer expireDays = 90;

        /**
         * 密码历史记录数量
         */
        private Integer historyCount = 5;
    }
}
