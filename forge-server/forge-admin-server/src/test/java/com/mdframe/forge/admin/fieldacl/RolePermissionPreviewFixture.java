package com.mdframe.forge.admin.fieldacl;

import com.mdframe.forge.employee.EmployeeAccess;
import com.mdframe.forge.employee.controller.EmployeeExportController;
import com.mdframe.forge.plugin.system.controller.RolePermissionPreviewController;
import com.mdframe.forge.plugin.system.controller.SysRegionController;
import com.mdframe.forge.plugin.system.controller.SysRoleController;
import com.mdframe.forge.plugin.system.entity.SysClient;
import com.mdframe.forge.plugin.system.entity.SysOrg;
import com.mdframe.forge.plugin.system.entity.SysRegion;
import com.mdframe.forge.plugin.system.entity.SysTenant;
import com.mdframe.forge.plugin.system.entity.SysUser;
import com.mdframe.forge.plugin.system.mapper.RolePermissionPreviewMapper;
import com.mdframe.forge.plugin.system.mapper.SysOrgMapper;
import com.mdframe.forge.plugin.system.mapper.SysRegionMapper;
import com.mdframe.forge.plugin.system.mapper.SysResourceMapper;
import com.mdframe.forge.plugin.system.mapper.SysRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysRoleOrgMapper;
import com.mdframe.forge.plugin.system.mapper.SysRoleResourceMapper;
import com.mdframe.forge.plugin.system.mapper.SysTenantMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserOrgMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserOrgRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserTenantMapper;
import com.mdframe.forge.plugin.system.permissionpreview.PageOperationAccess;
import com.mdframe.forge.plugin.system.permissionpreview.RegisteredPagePermissionPreview;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewFacade;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewSubjects;
import com.mdframe.forge.plugin.system.service.IClientService;
import com.mdframe.forge.plugin.system.service.ISysTenantPackageService;
import com.mdframe.forge.plugin.system.service.impl.PermissionServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysResourceServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysRegionServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.SysRoleServiceImpl;
import com.mdframe.forge.plugin.system.service.impl.UserLoadServiceImpl;
import com.mdframe.forge.starter.apiconfig.service.IApiConfigManager;
import com.mdframe.forge.starter.auth.interceptor.ApiPermissionInterceptor;
import com.mdframe.forge.starter.auth.service.ICaptchaService;
import com.mdframe.forge.starter.auth.service.ApiAccessEvaluator;
import com.mdframe.forge.starter.cache.service.ICacheService;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.mapper.DataScopeOrgMapper;
import com.mdframe.forge.starter.datascope.mapper.DataScopeRegionMapper;
import com.mdframe.forge.starter.datascope.mapper.DataScopeRoleMapper;
import com.mdframe.forge.starter.datascope.mapper.SysDataScopeConfigMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleDataScopeMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleModuleDataScopeMapper;
import com.mdframe.forge.starter.datascope.service.impl.DataScopeServiceImpl;
import com.mdframe.forge.starter.plugin.feature.CommunityFeatureGate;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.sql.DataSource;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DataScopeProperties.class)
@Import({RoleFieldPermissionFixture.class, RolePermissionPreviewController.class, RolePermissionPreviewFacade.class,
        RolePermissionPreviewSubjects.class, EmployeeAccess.class, EmployeeExportController.class,
        PermissionServiceImpl.class, PageOperationAccess.class, RegisteredPagePermissionPreview.class, ApiAccessEvaluator.class,
        SysRoleController.class, SysRegionController.class})
class RolePermissionPreviewFixture {

    static final List<String> MAPPER_FILES = List.of(
            "RolePermissionPreviewMapper", "SysUserOrgRoleMapper", "SysUserOrgMapper", "SysUserTenantMapper",
            "SysRoleResourceMapper", "SysResourceMapper", "SysOrgMapper", "SysRegionMapper", "datascope/SysDataScopeConfigMapper",
            "datascope/DataScopeRoleMapper", "datascope/DataScopeOrgMapper", "datascope/DataScopeRegionMapper",
            "datascope/SysRoleDataScopeMapper", "datascope/SysRoleModuleDataScopeMapper");

    @Bean
    RolePermissionPreviewMapper previewMapper(SqlSessionTemplate session) {
        return session.getMapper(RolePermissionPreviewMapper.class);
    }

    @Bean
    SysResourceMapper resourceMapper(SqlSessionTemplate session) {
        return session.getMapper(SysResourceMapper.class);
    }

    @Bean
    SysRegionMapper regionMapper(SqlSessionTemplate session) {
        return session.getMapper(SysRegionMapper.class);
    }

    @Bean
    SysRegionServiceImpl regionDictionary(SysRegionMapper regions, DataScopeServiceImpl scopes) {
        return new SysRegionServiceImpl(regions, mock(ICacheService.class), scopes);
    }

    @Bean
    SysRoleServiceImpl roleSettings(SqlSessionTemplate session, SysRoleMapper roles, SysResourceMapper resources,
                                    SysResourceServiceImpl resourceService, SysUserMapper users, DataScopeServiceImpl scopes) {
        return new SysRoleServiceImpl(roles, mock(SysRoleOrgMapper.class), session.getMapper(SysRoleResourceMapper.class),
                mock(SysTenantMapper.class), mock(SysUserRoleMapper.class), session.getMapper(SysUserOrgRoleMapper.class),
                session.getMapper(SysOrgMapper.class), users, session.getMapper(SysUserTenantMapper.class), resources,
                session.getMapper(SysDataScopeConfigMapper.class), session.getMapper(SysRoleDataScopeMapper.class),
                session.getMapper(SysRoleModuleDataScopeMapper.class), scopes, resourceService);
    }

    @Bean
    SysResourceServiceImpl resources(SqlSessionTemplate session, SysResourceMapper mapper,
                                    PermissionServiceImpl permissions) {
        return new SysResourceServiceImpl(mapper, mock(SysUserRoleMapper.class),
                session.getMapper(SysRoleResourceMapper.class), permissions, new CommunityFeatureGate(),
                mock(ISysTenantPackageService.class));
    }

    @Bean
    DataScopeServiceImpl dataScopes(SqlSessionTemplate session, DataScopeProperties properties,
                                    ApplicationEventPublisher events) {
        return new DataScopeServiceImpl(session.getMapper(SysDataScopeConfigMapper.class),
                session.getMapper(DataScopeRoleMapper.class), session.getMapper(DataScopeOrgMapper.class),
                session.getMapper(SysRoleDataScopeMapper.class), session.getMapper(SysRoleModuleDataScopeMapper.class),
                session.getMapper(DataScopeRegionMapper.class), properties, events);
    }

    @Bean
    UserLoadServiceImpl userLoader(SqlSessionTemplate session, SysUserMapper users, SysRoleMapper roles,
                                  SysResourceMapper resources) {
        SysTenantMapper tenants = mock(SysTenantMapper.class);
        when(tenants.selectById(anyLong())).thenAnswer(call -> {
            SysTenant tenant = new SysTenant();
            tenant.setId(call.getArgument(0));
            tenant.setTenantStatus(1);
            return tenant;
        });
        SysOrgMapper orgs = mock(SysOrgMapper.class);
        SysOrg engineering = org(73L, "研发部");
        engineering.setRegionCode("150000");
        when(orgs.selectById(73L)).thenReturn(engineering);
        when(orgs.selectById(74L)).thenReturn(org(74L, "财务部"));
        SysRegionMapper regions = mock(SysRegionMapper.class);
        SysRegion province = new SysRegion();
        province.setCode("150000");
        province.setLevel(1);
        when(regions.selectById(province.getCode())).thenReturn(province);
        return new UserLoadServiceImpl(users, mock(SysUserRoleMapper.class),
                session.getMapper(SysUserOrgRoleMapper.class), roles, session.getMapper(SysUserOrgMapper.class),
                session.getMapper(SysUserTenantMapper.class), tenants, session.getMapper(SysRoleResourceMapper.class),
                resources, mock(ICaptchaService.class), orgs, regions, new CommunityFeatureGate());
    }

    private static SysOrg org(long id, String name) {
        SysOrg org = new SysOrg();
        org.setId(id);
        org.setOrgName(name);
        return org;
    }

    @Bean
    SysUserMapper userMapper(DataSource source) {
        JdbcTemplate jdbc = new JdbcTemplate(source);
        SysUserMapper users = mock(SysUserMapper.class);
        when(users.selectById(anyLong())).thenAnswer(call -> jdbc.query(
                "SELECT id, tenant_id, user_type, user_status, username, real_name, allowed_clients FROM sys_user WHERE id = ?",
                (row, index) -> {
                    SysUser user = new SysUser();
                    user.setId(row.getLong("id"));
                    user.setTenantId(row.getLong("tenant_id"));
                    user.setUserType(row.getInt("user_type"));
                    user.setUserStatus(row.getInt("user_status"));
                    user.setUsername(row.getString("username"));
                    user.setRealName(row.getString("real_name"));
                    user.setAllowedClients(row.getString("allowed_clients"));
                    return user;
                }, (Long) call.getArgument(0)).stream().findFirst().orElse(null));
        return users;
    }

    @Bean
    IClientService clients() {
        IClientService clients = mock(IClientService.class);
        SysClient pc = new SysClient();
        pc.setClientCode("pc");
        pc.setStatus(1);
        when(clients.getByCode("pc")).thenReturn(pc);
        SysClient mobile = new SysClient();
        mobile.setClientCode("h5");
        mobile.setStatus(1);
        when(clients.getByCode("h5")).thenReturn(mobile);
        return clients;
    }

    @Bean
    AuthProperties authProperties() {
        AuthProperties properties = new AuthProperties();
        properties.setEnableApiPermission(true);
        return properties;
    }

    @Bean
    IApiConfigManager apiConfigManager() {
        return mock(IApiConfigManager.class);
    }

    @Bean
    WebMvcConfigurer previewApiChecks(PermissionServiceImpl permissions, AuthProperties auth, IApiConfigManager config) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new ApiPermissionInterceptor(permissions, auth, config))
                        .excludePathPatterns(RoleFieldPermissionFixture.FIXTURE_SESSION);
            }
        };
    }
}
