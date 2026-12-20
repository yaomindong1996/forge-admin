package com.mdframe.forge.starter.auth.config;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.starter.config.config.SecurityConfig;
import com.mdframe.forge.starter.config.service.ConfigManagerService;
import com.mdframe.forge.starter.property.event.ConfigRefreshEvent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SaTokenConfigLoaderTest {

    @Test
    void refreshUsesTheStandardHeaderWithLegacyStoredSettings() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        SecurityConfig security = mapper.readValue("""
                {"saToken":{"tokenName":"Authorization1","tokenPrefix":"Legacy",
                            "isReadHeader":false,"timeout":900,"isReadCookie":true}}
                """, SecurityConfig.class);
        var serialized = mapper.valueToTree(security).get("saToken");
        assertThat(serialized.get("tokenName").asText()).isEqualTo("Authorization");
        assertThat(serialized.get("tokenPrefix").asText()).isEqualTo("Bearer");
        assertThat(serialized.get("isReadHeader").asBoolean()).isTrue();

        ConfigManagerService manager = mock(ConfigManagerService.class);
        when(manager.getSecurityConfig()).thenReturn(security);
        SaTokenConfig previous = SaManager.getConfig();
        try {
            SaTokenConfig runtime = new SaTokenConfig();
            runtime.setTokenName("Authorization1");
            runtime.setIsReadHeader(false);
            SaManager.setConfig(runtime);
            new SaTokenConfigLoader(manager).onApplicationEvent(new ConfigRefreshEvent(this, null, null));

            assertStandardHeader(runtime);
            assertThat(runtime.getTimeout()).isEqualTo(900);
            assertThat(runtime.getIsReadCookie()).isTrue();
        } finally {
            SaManager.setConfig(previous);
        }
    }

    @Test
    void startupKeepsTheStandardHeaderWhenLoadingStoredSettingsFails() {
        ConfigManagerService manager = mock(ConfigManagerService.class);
        when(manager.getSecurityConfig()).thenThrow(new IllegalStateException("configuration unavailable"));
        SaTokenConfig previous = SaManager.getConfig();
        try {
            SaTokenConfig runtime = new SaTokenConfig();
            runtime.setTimeout(1800);
            SaManager.setConfig(runtime);
            new SaTokenConfigLoader(manager).run(null);

            assertStandardHeader(runtime);
            assertThat(runtime.getTimeout()).isEqualTo(1800);
        } finally {
            SaManager.setConfig(previous);
        }
    }

    private static void assertStandardHeader(SaTokenConfig runtime) {
        assertThat(runtime.getTokenName()).isEqualTo("Authorization");
        assertThat(runtime.getTokenPrefix()).isEqualTo("Bearer");
        assertThat(runtime.getIsReadHeader()).isTrue();
    }
}
