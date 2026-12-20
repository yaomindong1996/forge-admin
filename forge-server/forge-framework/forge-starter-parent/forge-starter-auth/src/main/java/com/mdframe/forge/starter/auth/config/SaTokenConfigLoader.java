package com.mdframe.forge.starter.auth.config;

import cn.dev33.satoken.SaManager;
import com.mdframe.forge.starter.config.config.SecurityConfig;
import com.mdframe.forge.starter.config.service.ConfigManagerService;
import com.mdframe.forge.starter.property.event.ConfigRefreshEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;


@Slf4j
@Component
@RequiredArgsConstructor
public class SaTokenConfigLoader implements ApplicationRunner, ApplicationListener<ConfigRefreshEvent> {

    private final ConfigManagerService configManagerService;

    @Override
    public void run(ApplicationArguments args) {
        applyConfig();
    }

    public void applyConfig() {
        cn.dev33.satoken.config.SaTokenConfig config = SaManager.getConfig();
        config.setTokenName(SecurityConfig.AUTHORIZATION_HEADER);
        config.setTokenPrefix(SecurityConfig.BEARER_PREFIX);
        config.setIsReadHeader(true);
        try {
            SecurityConfig securityConfig = configManagerService.getSecurityConfig();
            if (securityConfig == null) {
                return;
            }
            SecurityConfig.SaTokenConfig securityConfigSaToken = securityConfig.getSaToken();
            
            if (securityConfigSaToken == null) {
                return;
            }
            
            config.setTimeout(securityConfigSaToken.getTimeout());
            config.setActiveTimeout(securityConfigSaToken.getActivityTimeout());
            config.setIsConcurrent(securityConfigSaToken.getIsConcurrent());
            config.setIsShare(securityConfigSaToken.getIsShare());
            config.setIsReadBody(securityConfigSaToken.getIsReadBody());
            config.setIsReadCookie(securityConfigSaToken.getIsReadCookie());
            log.info("Sa-Token配置已从数据库加载并应用: tokenName={}, timeout={}s, activeTimeout={}s, " +
                            "isConcurrent={}, isShare={}, tokenStyle={}",
                    config.getTokenName(), config.getTimeout(), config.getActiveTimeout(),
                    config.getIsConcurrent(), config.getIsShare(), config.getTokenStyle());
        } catch (Exception e) {
            log.warn("从数据库加载Sa-Token配置失败，使用yml默认配置: {}", e.getMessage());
        } finally {
            SaManager.setConfig(config);
        }
    }
    
    @Override
    public void onApplicationEvent(ConfigRefreshEvent event) {
        log.info("sa-Token配置发生变化");
        applyConfig();
    }
}
