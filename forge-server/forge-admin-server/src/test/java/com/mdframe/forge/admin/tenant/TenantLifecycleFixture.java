package com.mdframe.forge.admin.tenant;

import cn.dev33.satoken.filter.SaTokenContextFilterForJakartaServlet;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.system.auth.PasswordPolicySupport;
import com.mdframe.forge.plugin.system.controller.SysDictDataController;
import com.mdframe.forge.plugin.system.controller.SysOrgController;
import com.mdframe.forge.plugin.system.controller.SysTenantController;
import com.mdframe.forge.plugin.system.controller.SysUserController;
import com.mdframe.forge.plugin.system.listener.DictChangeEventListener;
import com.mdframe.forge.plugin.system.mapper.SysTenantMapper;
import com.mdframe.forge.plugin.system.service.IUserLoadService;
import com.mdframe.forge.plugin.system.service.TenantBaseDataBootstrapService;
import com.mdframe.forge.plugin.system.service.impl.PermissionServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysDictDataServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysOrgServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysResourceServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysTenantPackageServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysTenantServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysUserServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.UserLoadServiceImpl;
import com.mdframe.forge.starter.apiconfig.service.IApiConfigManager;
import com.mdframe.forge.starter.auth.domain.UserResourceTreeVO;
import com.mdframe.forge.starter.auth.exception.SaTokenExceptionHandler;
import com.mdframe.forge.starter.auth.interceptor.ApiPermissionInterceptor;
import com.mdframe.forge.starter.auth.service.ICaptchaService;
import com.mdframe.forge.starter.cache.managed.ForgeManagedCacheManager;
import com.mdframe.forge.starter.cache.managed.aop.ForgeCacheAspect;
import com.mdframe.forge.starter.cache.managed.context.SessionCacheIdentityProvider;
import com.mdframe.forge.starter.cache.managed.definition.CacheDefinitionResolver;
import com.mdframe.forge.starter.cache.managed.enums.CacheMode;
import com.mdframe.forge.starter.cache.managed.key.ForgeCacheKeyResolver;
import com.mdframe.forge.starter.cache.managed.model.CacheDefinition;
import com.mdframe.forge.starter.cache.managed.model.CachePolicyOverride;
import com.mdframe.forge.starter.cache.managed.properties.ManagedCacheProperties;
import com.mdframe.forge.starter.cache.managed.transaction.CacheTransactionExecutor;
import com.mdframe.forge.starter.config.service.ConfigManagerService;
import com.mdframe.forge.starter.core.annotation.api.ApiPermissionIgnore;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.orm.handler.InjectionMetaObjectHandler;
import com.mdframe.forge.starter.orm.interceptor.CountOnePaginationInnerInterceptor;
import com.mdframe.forge.starter.plugin.feature.CommunityFeatureGate;
import com.mdframe.forge.starter.tenant.config.TenantProperties;
import com.mdframe.forge.starter.tenant.handler.DefaultTenantLineHandler;
import com.mdframe.forge.starter.tenant.interceptor.TenantInterceptor;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.sql.DataSource;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;

@Configuration(proxyBeanMethods = false)
@EnableWebMvc
@EnableTransactionManagement(proxyTargetClass = true)
@EnableAspectJAutoProxy(proxyTargetClass = true)
@MapperScan(basePackageClasses = SysTenantMapper.class, annotationClass = Mapper.class, lazyInitialization = "true")
@ImportAutoConfiguration(DispatcherServletAutoConfiguration.class)
@Import({SpringUtil.class, SysTenantController.class, SysUserController.class, SysDictDataController.class,
        SysOrgController.class, SysTenantServiceImpl.class, SysUserServiceImpl.class, SysOrgServiceImpl.class,
        SysDictDataServiceImpl.class, TenantBaseDataBootstrapService.class, SysTenantPackageServiceImpl.class,
        SysResourceServiceImpl.class, UserLoadServiceImpl.class, PasswordPolicySupport.class,
        PermissionServiceImpl.class, DictChangeEventListener.class, SaTokenExceptionHandler.class,
        TenantLifecycleFixture.TestSession.class, TenantLifecycleFixture.TestErrors.class})
class TenantLifecycleFixture {

    static final String SESSION_PATH = "/test/tenant-lifecycle/session";

    @Bean
    WebMvcConfigurer tenantWebMvc(PermissionServiceImpl permissions, IApiConfigManager apiConfigs) {
        AuthProperties properties = new AuthProperties();
        properties.setEnableApiPermission(true);
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new SaInterceptor(handler -> StpUtil.checkLogin()))
                        .excludePathPatterns(SESSION_PATH);
                registry.addInterceptor(new TenantInterceptor()).excludePathPatterns(SESSION_PATH);
                registry.addInterceptor(new ApiPermissionInterceptor(permissions, properties, apiConfigs))
                        .excludePathPatterns(SESSION_PATH);
            }
        };
    }

    @Bean
    TomcatServletWebServerFactory webServerFactory() {
        TomcatServletWebServerFactory factory = new TomcatServletWebServerFactory(0);
        factory.setAddress(InetAddress.getLoopbackAddress());
        return factory;
    }

    @Bean
    SaTokenContextFilterForJakartaServlet saTokenContextFilter() {
        return new SaTokenContextFilterForJakartaServlet();
    }

    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase dataSource() {
        return new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .setName("tenant_lifecycle_" + UUID.randomUUID() + ";MODE=MySQL")
                .addScript("classpath:tenant-lifecycle/schema.sql").build();
    }

    @Bean
    DataSourceTransactionManager transactionManager(DataSource source) {
        return new DataSourceTransactionManager(source);
    }

    @Bean
    MybatisSqlSessionFactoryBean sqlSessionFactory(DataSource source) {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new DefaultTenantLineHandler(new TenantProperties())));
        interceptor.addInnerInterceptor(new CountOnePaginationInnerInterceptor());
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setConfiguration(configuration);
        factory.setGlobalConfig(GlobalConfigUtils.defaults().setMetaObjectHandler(new InjectionMetaObjectHandler()));
        factory.setPlugins(interceptor);
        factory.setMapperLocations(Arrays.stream(new String[]{"SysTenantMapper", "SysUserMapper", "SysUserOrgMapper",
                "SysUserRoleMapper", "SysUserOrgRoleMapper", "SysUserPostMapper", "SysUserTenantMapper", "SysOrgMapper",
                "SysRoleMapper", "SysResourceMapper", "SysDictDataMapper", "TenantBaseDataBootstrapMapper"})
                .map(name -> new ClassPathResource("mapper/" + name + ".xml")).toArray(Resource[]::new));
        return factory;
    }

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper().findAndRegisterModules();
    }

    @Bean
    ForgeCacheAspect dictionaryCache(ObjectMapper json) {
        ManagedCacheProperties properties = new ManagedCacheProperties();
        properties.setApplicationCode("tenant-lifecycle-test");
        CacheDefinitionResolver definitions = new CacheDefinitionResolver(properties);
        ForgeManagedCacheManager manager = new ForgeManagedCacheManager(null, properties);
        CacheDefinition dictionary = definitions.resolve(SysDictDataServiceImpl.class, "system:dict-data");
        manager.register(dictionary);
        manager.applyOverride(new CachePolicyOverride(properties.getApplicationCode(), dictionary.cacheName(),
                true, CacheMode.LOCAL, 60, 1800, 100, false, 30, 1));
        return new ForgeCacheAspect(manager, definitions,
                new ForgeCacheKeyResolver(json, new SessionCacheIdentityProvider()),
                new CacheTransactionExecutor(), properties);
    }

    @Bean
    CommunityFeatureGate featureGate() {
        return new CommunityFeatureGate();
    }

    @Bean
    IApiConfigManager apiConfigs() {
        return mock(IApiConfigManager.class);
    }

    @Bean
    ICaptchaService captchaService() {
        return mock(ICaptchaService.class);
    }

    @Bean
    ConfigManagerService configurationManager() {
        return mock(ConfigManagerService.class);
    }

    @RestController
    record TestSession(IUserLoadService users, SysResourceServiceImpl resources) {
        @PostMapping(SESSION_PATH)
        RespInfo<String> login(@RequestParam String account, @RequestParam String password,
                              @RequestParam Long tenantId) {
            LoginUser session = users.authenticateByUsernamePassword(account, password, tenantId);
            session.setUserClient("pc");
            StpUtil.login(session.getUserId());
            SessionHelper.setLoginUser(session);
            return RespInfo.success(StpUtil.getTokenValue());
        }

        @GetMapping("/test/tenant-lifecycle/user")
        @ApiPermissionIgnore
        RespInfo<LoginUser> currentUser() {
            return RespInfo.success(SessionHelper.getLoginUser());
        }

        @GetMapping("/test/tenant-lifecycle/menus")
        RespInfo<List<UserResourceTreeVO>> menus() {
            return RespInfo.success(resources.selectCurrentUserMenuTree());
        }
    }

    @RestControllerAdvice
    static class TestErrors {
        @ExceptionHandler(BusinessException.class)
        RespInfo<Void> businessError(BusinessException error) {
            return RespInfo.error(error.getCode(), error.getMessage());
        }
    }
}
