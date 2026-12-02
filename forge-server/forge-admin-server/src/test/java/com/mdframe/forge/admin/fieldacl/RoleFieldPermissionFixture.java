package com.mdframe.forge.admin.fieldacl;

import cn.dev33.satoken.filter.SaTokenContextFilterForJakartaServlet;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.employee.controller.EmployeeController;
import com.mdframe.forge.employee.mapper.EmployeeMapper;
import com.mdframe.forge.employee.service.impl.EmployeeServiceImpl;
import com.mdframe.forge.plugin.system.controller.SysFieldPermissionController;
import com.mdframe.forge.plugin.system.mapper.SysRoleMapper;
import com.mdframe.forge.starter.auth.exception.SaTokenExceptionHandler;
import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclCatalog;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclRequestBodyAdvice;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclResponseAdvice;
import com.mdframe.forge.starter.datascope.mapper.SysFieldAccessPolicyMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleFieldPermissionMapper;
import com.mdframe.forge.starter.datascope.service.impl.FieldPermissionServiceImpl;
import com.mdframe.forge.starter.orm.interceptor.CountOnePaginationInnerInterceptor;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.sql.DataSource;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Set;

@Configuration(proxyBeanMethods = false)
@EnableWebMvc
@EnableTransactionManagement
@ImportAutoConfiguration(DispatcherServletAutoConfiguration.class)
@Import({EmployeeController.class, EmployeeServiceImpl.class, SysFieldPermissionController.class,
        FieldAclCatalog.class, FieldAclResponseAdvice.class, FieldAclRequestBodyAdvice.class,
        SaTokenExceptionHandler.class, RoleFieldPermissionFixture.FixtureSession.class,
        RoleFieldPermissionFixture.FixtureErrors.class})
class RoleFieldPermissionFixture implements WebMvcConfigurer {

    static final String FIXTURE_SESSION = "/test/field-permission/session";

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handler -> StpUtil.checkLogin()))
                .excludePathPatterns(FIXTURE_SESSION);
    }

    @Bean
    TomcatServletWebServerFactory webServerFactory() throws UnknownHostException {
        TomcatServletWebServerFactory factory = new TomcatServletWebServerFactory(0);
        factory.setAddress(InetAddress.getByName("127.0.0.1"));
        return factory;
    }

    @Bean
    SaTokenContextFilterForJakartaServlet saTokenContextFilter() {
        return new SaTokenContextFilterForJakartaServlet();
    }

    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase dataSource() {
        EmbeddedDatabase database = new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).addScript("classpath:field-permission/schema.sql").build();
        JdbcTemplate jdbc = new JdbcTemplate(database);
        jdbc.execute("SET MODE PostgreSQL");
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/postgresql/migration/V1.0.249__add_role_field_access_level.sql")).execute(database);
        jdbc.update("""
                INSERT INTO sys_role_field_permission (tenant_id, role_id, object_code, field_code, access_level)
                VALUES (2, 13, 'legacy_employee', 'phone', 'MASKED')
                """);
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/postgresql/migration/V1.0.250__add_role_field_mask_rule.sql")).execute(database);
        return database;
    }

    @Bean
    DataSourceTransactionManager transactionManager(DataSource source) {
        return new DataSourceTransactionManager(source);
    }

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper().findAndRegisterModules();
    }

    @Bean
    SqlSessionTemplate sqlSession(DataSource source) throws Exception {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(EmployeeMapper.class);
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new CountOnePaginationInnerInterceptor());
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setConfiguration(configuration);
        factory.setPlugins(interceptor);
        factory.setMapperLocations(new ClassPathResource("mapper/SysRoleMapper.xml"),
                new ClassPathResource("mapper/datascope/SysFieldAccessPolicyMapper.xml"),
                new ClassPathResource("mapper/datascope/SysRoleFieldPermissionMapper.xml"));
        return new SqlSessionTemplate(factory.getObject());
    }

    @Bean
    EmployeeMapper employeeMapper(SqlSessionTemplate session) {
        return session.getMapper(EmployeeMapper.class);
    }

    @Bean
    SysRoleMapper roleMapper(SqlSessionTemplate session) {
        return session.getMapper(SysRoleMapper.class);
    }

    @Bean
    FieldPermissionServiceImpl fieldPermissions(SqlSessionTemplate session, ApplicationEventPublisher events) {
        return new FieldPermissionServiceImpl(session.getMapper(SysFieldAccessPolicyMapper.class),
                session.getMapper(SysRoleFieldPermissionMapper.class), events);
    }

    enum Actor {
        ADMIN(21L, 1L, List.of()), FIELD_OPERATOR(22L, 1L, List.of(11L)),
        HR_OPERATOR(23L, 1L, List.of(12L)), BOTH_ROLES(24L, 1L, List.of(11L, 12L)),
        OTHER_TENANT(25L, 2L, List.of(13L));

        private final long id;
        private final long tenantId;
        private final List<Long> roles;

        Actor(long id, long tenantId, List<Long> roles) {
            this.id = id;
            this.tenantId = tenantId;
            this.roles = roles;
        }

        LoginUser loginUser() {
            LoginUser user = new LoginUser();
            user.setUserId(id);
            user.setTenantId(tenantId);
            user.setRoleIds(roles);
            user.setUserType(2);
            user.setPermissions(this == ADMIN
                    ? Set.of("system:fieldPermission:query", "system:fieldPermission:edit") : Set.of());
            return user;
        }
    }

    @RestController
    static class FixtureSession {
        @PostMapping(FIXTURE_SESSION)
        String login(@RequestParam Actor actor) {
            LoginUser user = actor.loginUser();
            StpUtil.login(user.getUserId());
            SessionHelper.setLoginUser(user);
            return StpUtil.getTokenValue();
        }
    }

    @RestControllerAdvice
    static class FixtureErrors {
        @ExceptionHandler(BusinessException.class)
        RespInfo<Void> handle(BusinessException error) {
            return RespInfo.error(error.getCode(), error.getMessage());
        }
    }
}
