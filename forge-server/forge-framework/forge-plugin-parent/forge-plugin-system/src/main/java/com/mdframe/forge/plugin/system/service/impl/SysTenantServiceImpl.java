package com.mdframe.forge.plugin.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.mdframe.forge.plugin.system.constant.SystemConstants;
import com.mdframe.forge.plugin.system.dto.SysTenantDTO;
import com.mdframe.forge.plugin.system.dto.SysTenantQuery;
import com.mdframe.forge.plugin.system.dto.SysUserQuery;
import com.mdframe.forge.plugin.system.entity.SysTenant;
import com.mdframe.forge.plugin.system.entity.SysUser;
import com.mdframe.forge.plugin.system.entity.SysUserOrg;
import com.mdframe.forge.plugin.system.entity.SysUserOrgRole;
import com.mdframe.forge.plugin.system.entity.SysUserPost;
import com.mdframe.forge.plugin.system.entity.SysUserRole;
import com.mdframe.forge.plugin.system.entity.SysUserTenant;
import com.mdframe.forge.plugin.system.mapper.SysTenantMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserOrgMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserPostMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserOrgRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserTenantMapper;
import com.mdframe.forge.plugin.system.service.ISysTenantPackageService;
import com.mdframe.forge.plugin.system.service.ISysTenantService;
import com.mdframe.forge.plugin.system.service.ISysUserService;
import com.mdframe.forge.plugin.system.service.IUserLoadService;
import com.mdframe.forge.plugin.system.service.TenantBaseDataBootstrapService;
import com.mdframe.forge.plugin.system.service.TenantPackageResolution;
import com.mdframe.forge.plugin.system.vo.SysUserTenantVO;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import com.mdframe.forge.starter.core.enums.EnableStatus;

/**
 * 租户Service实现类
 */
@Service
@RequiredArgsConstructor
public class SysTenantServiceImpl extends ServiceImpl<SysTenantMapper, SysTenant> implements ISysTenantService {

    private static final Long DEFAULT_TENANT_ID = 1L;

    private final SysTenantMapper tenantMapper;
    private final SysUserMapper userMapper;
    private final SysUserTenantMapper userTenantMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserOrgRoleMapper userOrgRoleMapper;
    private final SysUserOrgMapper userOrgMapper;
    private final SysUserPostMapper userPostMapper;
    private final IUserLoadService userLoadService;
    private final ISysUserService userService;
    private final TenantBaseDataBootstrapService tenantBaseDataBootstrapService;
    private final ISysTenantPackageService tenantPackageService;

    @Override
    public IPage<SysTenant> selectTenantPage(SysTenantQuery query) {
        LoginUser loginUser = requireLoginUser();
        LambdaQueryWrapper<SysTenant> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotBlank(query.getTenantName()), SysTenant::getTenantName, query.getTenantName())
                .like(StringUtils.isNotBlank(query.getContactPerson()), SysTenant::getContactPerson, query.getContactPerson())
                .eq(query.getTenantStatus() != null, SysTenant::getTenantStatus, query.getTenantStatus())
                .orderByDesc(SysTenant::getCreateTime);
        if (!loginUser.isAdmin()) {
            wrapper.eq(SysTenant::getId, loginUser.getTenantId());
        }

        Page<SysTenant> page = new Page<>(query.getPageNum(), query.getPageSize());
        return tenantMapper.selectPage(page, wrapper);
    }

    @Override
    public SysTenant selectTenantById(Long id) {
        assertCanAccessTenant(id);
        return tenantMapper.selectById(id);
    }
    
    @Override
    public SysTenant selectUserTenantConfig(Long tenantId) {
        LoginUser loginUser = SessionHelper.getLoginUser();
        Long targetTenantId = tenantId != null ? tenantId : loginUser.getTenantId();
        assertCanAccessTenant(targetTenantId);
        return tenantMapper.selectById(targetTenantId);
    }

    @Override
    public SysTenant selectEnabledTenantForLogin(Long tenantId) {
        if (tenantId == null) {
            return null;
        }
        return TenantContextHolder.executeIgnore(() -> tenantMapper.selectEnabledTenantById(tenantId));
    }

    @Override
    public List<SysUserTenantVO> selectCurrentUserTenants() {
        LoginUser loginUser = requireLoginUser();
        if (loginUser.isAdmin()) {
            return TenantContextHolder.executeIgnore(() -> tenantMapper.selectList(
                            new LambdaQueryWrapper<SysTenant>()
                                    .eq(SysTenant::getTenantStatus, 1)
                                    .orderByAsc(SysTenant::getId)))
                    .stream()
                    .map(tenant -> {
                        SysUserTenantVO vo = new SysUserTenantVO();
                        vo.setUserId(loginUser.getUserId());
                        vo.setTenantId(tenant.getId());
                        vo.setTenantName(tenant.getTenantName());
                        vo.setTenantStatus(tenant.getTenantStatus());
                        vo.setExpireTime(tenant.getExpireTime());
                        vo.setMemberType(1);
                        vo.setIsDefault(tenant.getId().equals(loginUser.getTenantId()) ? 1 : 0);
                        vo.setStatus(EnableStatus.ENABLED.getCode());
                        return vo;
                    })
                    .toList();
        }
        return TenantContextHolder.executeIgnore(() -> userTenantMapper.selectUserTenants(loginUser.getUserId(), true));
    }

    @Override
    public List<SysTenant> selectAssignableTenantOptions() {
        LoginUser loginUser = requireLoginUser();
        LambdaQueryWrapper<SysTenant> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysTenant::getTenantStatus, 1)
                .orderByAsc(SysTenant::getId);
        if (!loginUser.isAdmin()) {
            wrapper.eq(SysTenant::getId, loginUser.getTenantId());
        }
        return TenantContextHolder.executeIgnore(() -> tenantMapper.selectList(wrapper));
    }

    @Override
    public IPage<SysUser> selectTenantUsers(Long tenantId, SysUserQuery query) {
        assertCanManageTenant(tenantId);
        SysUserQuery userQuery = query == null ? new SysUserQuery() : query;
        return userService.selectTenantUserPage(tenantId, userQuery);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeTenantUser(Long tenantId, Long userId) {
        if (tenantId == null) {
            throw new RuntimeException("租户ID不能为空");
        }
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        assertCanManageTenant(tenantId);

        LoginUser loginUser = requireLoginUser();
        if (Objects.equals(loginUser.getUserId(), userId) && Objects.equals(loginUser.getTenantId(), tenantId)) {
            throw new RuntimeException("不能将当前登录用户移出当前租户");
        }

        SysUser user = TenantContextHolder.executeIgnore(() -> userMapper.selectById(userId));
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }

        SysUserTenant binding = TenantContextHolder.executeIgnore(() ->
                userTenantMapper.selectOne(new LambdaQueryWrapper<SysUserTenant>()
                        .eq(SysUserTenant::getUserId, userId)
                        .eq(SysUserTenant::getTenantId, tenantId)
                        .last("LIMIT 1")));
        if (binding == null) {
            throw new RuntimeException("用户未绑定该租户");
        }
        assertTenantUserRemovable(loginUser, user, binding, tenantId);

        return TenantContextHolder.executeIgnore(() -> {
            userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                    .eq(SysUserRole::getUserId, userId)
                    .eq(SysUserRole::getTenantId, tenantId));
            userOrgRoleMapper.delete(new LambdaQueryWrapper<SysUserOrgRole>()
                    .eq(SysUserOrgRole::getUserId, userId)
                    .eq(SysUserOrgRole::getTenantId, tenantId));
            userOrgMapper.delete(new LambdaQueryWrapper<SysUserOrg>()
                    .eq(SysUserOrg::getUserId, userId)
                    .eq(SysUserOrg::getTenantId, tenantId));
            userPostMapper.delete(new LambdaQueryWrapper<SysUserPost>()
                    .eq(SysUserPost::getUserId, userId)
                    .eq(SysUserPost::getTenantId, tenantId));

            int deleted = userTenantMapper.delete(new LambdaQueryWrapper<SysUserTenant>()
                    .eq(SysUserTenant::getUserId, userId)
                    .eq(SysUserTenant::getTenantId, tenantId));
            if (deleted <= 0) {
                return false;
            }

            List<SysUserTenant> remainingBindings = userTenantMapper.selectList(new LambdaQueryWrapper<SysUserTenant>()
                    .eq(SysUserTenant::getUserId, userId)
                    .eq(SysUserTenant::getStatus, 1)
                    .orderByDesc(SysUserTenant::getIsDefault)
                    .orderByAsc(SysUserTenant::getTenantId));
            if (remainingBindings.isEmpty()) {
                // 与 removeUserFromTenant / 删租户清理一致：系统管理员只解绑，永不物理删除
                if (!Objects.equals(user.getUserType(), SystemConstants.UserType.SYSTEM_ADMIN)) {
                    userMapper.deleteById(userId);
                }
                return true;
            }

            SysUserTenant nextDefault = remainingBindings.stream()
                    .filter(item -> Objects.equals(item.getIsDefault(), 1))
                    .findFirst()
                    .orElse(remainingBindings.get(0));
            if (!Objects.equals(nextDefault.getIsDefault(), 1)) {
                SysUserTenant resetDefault = new SysUserTenant();
                resetDefault.setIsDefault(0);
                userTenantMapper.update(resetDefault, new LambdaQueryWrapper<SysUserTenant>()
                        .eq(SysUserTenant::getUserId, userId));

                nextDefault.setIsDefault(1);
                userTenantMapper.updateById(nextDefault);
            }

            if (Objects.equals(binding.getIsDefault(), 1) || Objects.equals(user.getTenantId(), tenantId)) {
                SysUser updateUser = new SysUser();
                updateUser.setId(userId);
                updateUser.setTenantId(nextDefault.getTenantId());
                userMapper.updateById(updateUser);
            }
            return true;
        });
    }

    @Override
    public LoginUser switchTenant(Long tenantId) {
        LoginUser currentUser = requireLoginUser();
        validateTenantAvailable(tenantId);
        if (!currentUser.isAdmin() && !isUserBoundTenant(currentUser.getUserId(), tenantId)) {
            throw new RuntimeException("用户未绑定该租户");
        }
        SysUser persisted = TenantContextHolder.executeIgnore(() -> userMapper.selectById(currentUser.getUserId()));
        if (persisted == null) {
            throw new RuntimeException("当前登录用户已失效，请重新登录");
        }
        LoginUser switchedUser = userLoadService.loadUserByUserId(currentUser.getUserId(), tenantId);
        switchedUser.setLoginTime(currentUser.getLoginTime());
        switchedUser.setLoginIp(currentUser.getLoginIp());
        switchedUser.setUserClient(currentUser.getUserClient());
        switchedUser.retainPasswordExpiryFrom(currentUser);
        SessionHelper.setLoginUser(switchedUser);
        TenantContextHolder.setTenantId(tenantId);
        return switchedUser;
    }
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean insertTenant(SysTenantDTO dto) {
        assertSuperAdmin();
        TenantPackageResolution resolution = tenantPackageService.resolve(dto.getPackageId());
        SysTenant tenant = new SysTenant();
        BeanUtil.copyProperties(dto, tenant, "bootstrapPackages");
        if (tenant.getPackageId() == null) {
            tenant.setPackageId(resolution.getPackageId());
        }
        // 表单显式 userLimit 优先；未传则用套餐配额
        if (dto.getUserLimit() == null && resolution.getUserLimit() != null) {
            tenant.setUserLimit(resolution.getUserLimit());
        }
        boolean inserted = tenantMapper.insert(tenant) > 0;
        if (inserted && tenant.getId() != null) {
            java.util.List<String> packages = dto.getBootstrapPackages() != null
                    ? dto.getBootstrapPackages()
                    : resolution.getBootstrapPackages();
            TenantBaseDataBootstrapService.BootstrapResult result =
                    tenantBaseDataBootstrapService.ensureFromDefaultTenant(
                            tenant.getId(),
                            packages,
                            tenant.getTenantName(),
                            resolution.getResourceIds());
            tenantPackageService.recordGrant(
                    tenant.getId(),
                    resolution,
                    new java.util.ArrayList<>(result.appliedPackages()));
        }
        return inserted;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantBaseDataBootstrapService.BootstrapResult bootstrapBaseData(Long tenantId, java.util.List<String> packages) {
        assertSuperAdmin();
        assertCanAccessTenant(tenantId);
        SysTenant existing = tenantMapper.selectById(tenantId);
        if (existing == null) {
            throw new BusinessException("租户不存在");
        }
        TenantPackageResolution resolution = existing.getPackageId() != null
                ? tenantPackageService.resolve(existing.getPackageId())
                : tenantPackageService.resolveDefault();
        java.util.List<String> effective = packages != null ? packages : resolution.getBootstrapPackages();
        TenantBaseDataBootstrapService.BootstrapResult result =
                tenantBaseDataBootstrapService.ensureFromDefaultTenant(
                        tenantId, effective, existing.getTenantName(), resolution.getResourceIds());
        if (existing.getPackageId() == null && resolution.getPackageId() != null) {
            SysTenant patch = new SysTenant();
            patch.setId(tenantId);
            patch.setPackageId(resolution.getPackageId());
            tenantMapper.updateById(patch);
        }
        tenantPackageService.recordGrant(tenantId, resolution, new java.util.ArrayList<>(result.appliedPackages()));
        return result;
    }

    @Override
    public boolean updateTenant(SysTenantDTO dto) {
        assertCanManageTenant(dto == null ? null : dto.getId());
        assertDefaultTenantNotDisabled(dto);
        SysTenant tenant = new SysTenant();
        BeanUtil.copyProperties(dto, tenant);
        return tenantMapper.updateById(tenant) > 0;
    }

    private void assertDefaultTenantNotDisabled(SysTenantDTO dto) {
        if (dto == null || !DEFAULT_TENANT_ID.equals(dto.getId())) {
            return;
        }
        if (dto.getTenantStatus() != null && !EnableStatus.ENABLED.matches(dto.getTenantStatus())) {
            throw new RuntimeException("默认租户不能禁用");
        }
        if (dto.getExpireTime() != null && dto.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("默认租户不能设置为已过期");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTenantById(Long id) {
        assertSuperAdmin();
        validateTenantDeletable(id);
        return TenantContextHolder.executeIgnore(() -> {
            cleanupTenantMemberships(id);
            return tenantMapper.deleteById(id) > 0;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTenantByIds(Long[] ids) {
        assertSuperAdmin();
        if (ids == null || ids.length == 0) {
            return false;
        }
        Arrays.stream(ids).forEach(this::validateTenantDeletable);
        return TenantContextHolder.executeIgnore(() -> {
            for (Long id : ids) {
                cleanupTenantMemberships(id);
            }
            return tenantMapper.deleteBatchIds(Arrays.asList(ids)) > 0;
        });
    }

    private void validateTenantDeletable(Long id) {
        if (id == null) {
            throw new RuntimeException("租户ID不能为空");
        }
        if (DEFAULT_TENANT_ID.equals(id)) {
            throw new RuntimeException("默认租户不能删除");
        }
        LoginUser loginUser = requireLoginUser();
        if (Objects.equals(loginUser.getTenantId(), id)) {
            throw new RuntimeException("不能删除当前所在租户，请先切换回默认租户后再删除");
        }
    }

    /**
     * 删除租户前清理成员：解绑关系；仅属于该租户的非系统管理员用户一并删除。
     * 系统管理员只解绑、永不物理删除。
     */
    private void cleanupTenantMemberships(Long tenantId) {
        List<SysUserTenant> bindings = userTenantMapper.selectList(new LambdaQueryWrapper<SysUserTenant>()
                .eq(SysUserTenant::getTenantId, tenantId));
        if (bindings == null || bindings.isEmpty()) {
            return;
        }
        for (SysUserTenant binding : bindings) {
            Long userId = binding.getUserId();
            if (userId == null) {
                continue;
            }
            SysUser user = userMapper.selectById(userId);
            userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                    .eq(SysUserRole::getUserId, userId)
                    .eq(SysUserRole::getTenantId, tenantId));
            userOrgRoleMapper.delete(new LambdaQueryWrapper<SysUserOrgRole>()
                    .eq(SysUserOrgRole::getUserId, userId)
                    .eq(SysUserOrgRole::getTenantId, tenantId));
            userOrgMapper.delete(new LambdaQueryWrapper<SysUserOrg>()
                    .eq(SysUserOrg::getUserId, userId)
                    .eq(SysUserOrg::getTenantId, tenantId));
            userPostMapper.delete(new LambdaQueryWrapper<SysUserPost>()
                    .eq(SysUserPost::getUserId, userId)
                    .eq(SysUserPost::getTenantId, tenantId));
            userTenantMapper.delete(new LambdaQueryWrapper<SysUserTenant>()
                    .eq(SysUserTenant::getUserId, userId)
                    .eq(SysUserTenant::getTenantId, tenantId));
            if (user == null) {
                continue;
            }
            if (Objects.equals(user.getUserType(), SystemConstants.UserType.SYSTEM_ADMIN)) {
                continue;
            }
            Long remaining = userTenantMapper.selectCount(new LambdaQueryWrapper<SysUserTenant>()
                    .eq(SysUserTenant::getUserId, userId)
                    .eq(SysUserTenant::getStatus, 1));
            if (remaining == null || remaining == 0) {
                userMapper.deleteById(userId);
            } else if (Objects.equals(user.getTenantId(), tenantId)) {
                SysUserTenant nextDefault = userTenantMapper.selectOne(new LambdaQueryWrapper<SysUserTenant>()
                        .eq(SysUserTenant::getUserId, userId)
                        .eq(SysUserTenant::getStatus, 1)
                        .orderByDesc(SysUserTenant::getIsDefault)
                        .orderByAsc(SysUserTenant::getTenantId)
                        .last("LIMIT 1"));
                if (nextDefault != null) {
                    SysUser updateUser = new SysUser();
                    updateUser.setId(userId);
                    updateUser.setTenantId(nextDefault.getTenantId());
                    userMapper.updateById(updateUser);
                }
            }
        }
    }

    private LoginUser requireLoginUser() {
        LoginUser loginUser = SessionHelper.getLoginUser();
        if (loginUser == null) {
            throw new RuntimeException("用户未登录");
        }
        return loginUser;
    }

    private void assertSuperAdmin() {
        LoginUser loginUser = requireLoginUser();
        if (!loginUser.isAdmin()) {
            throw new RuntimeException("只有超级管理员可以操作租户");
        }
    }

    private void assertCanAccessTenant(Long tenantId) {
        if (tenantId == null) {
            throw new RuntimeException("租户ID不能为空");
        }
        LoginUser loginUser = requireLoginUser();
        if (loginUser.isAdmin()) {
            return;
        }
        if (!tenantId.equals(loginUser.getTenantId())) {
            throw new RuntimeException("无权访问该租户");
        }
    }

    /**
     * 改租户、列成员、移出用户会改成员关系或把租户禁用。
     * 这些接口没有单独的 API 权限资源，只校验「会话租户相同」时，普通用户就能调用。
     * 超级管理员可操作任意租户；租户管理员只能操作当前租户。
     */
    private void assertCanManageTenant(Long tenantId) {
        if (tenantId == null) {
            throw new RuntimeException("租户ID不能为空");
        }
        LoginUser loginUser = requireLoginUser();
        if (loginUser.isAdmin()) {
            return;
        }
        if (loginUser.isTenantAdmin() && tenantId.equals(loginUser.getTenantId())) {
            return;
        }
        throw new RuntimeException("只有租户管理员可以维护当前租户");
    }

    private void validateTenantAvailable(Long tenantId) {
        SysTenant tenant = TenantContextHolder.executeIgnore(() -> tenantMapper.selectById(tenantId));
        if (tenant == null) {
            throw new RuntimeException("租户不存在");
        }
        if (tenant.getTenantStatus() == null || tenant.getTenantStatus() != 1) {
            throw new RuntimeException("租户已禁用");
        }
        if (tenant.getExpireTime() != null && tenant.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("租户已过期");
        }
    }

    private boolean isUserBoundTenant(Long userId, Long tenantId) {
        Long count = TenantContextHolder.executeIgnore(() ->
                userTenantMapper.selectCount(new LambdaQueryWrapper<SysUserTenant>()
                        .eq(SysUserTenant::getUserId, userId)
                        .eq(SysUserTenant::getTenantId, tenantId)
                        .eq(SysUserTenant::getStatus, 1)));
        return count != null && count > 0;
    }

    private void assertTenantUserRemovable(LoginUser loginUser, SysUser user, SysUserTenant binding, Long tenantId) {
        if (loginUser == null || loginUser.isAdmin()) {
            return;
        }
        if (user.getUserType() != null && user.getUserType() == 0) {
            throw new RuntimeException("无权操作超级管理员");
        }
        if (!Objects.equals(loginUser.getTenantId(), tenantId)) {
            throw new RuntimeException("无权访问该租户");
        }
        if (binding.getMemberType() != null && binding.getMemberType() != 2) {
            throw new RuntimeException("租户管理员只能维护普通用户");
        }
    }
}
