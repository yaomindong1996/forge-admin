package com.mdframe.forge.plugin.system.permissionpreview;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mdframe.forge.plugin.system.entity.SysClient;
import com.mdframe.forge.plugin.system.entity.SysRole;
import com.mdframe.forge.plugin.system.entity.SysUser;
import com.mdframe.forge.plugin.system.mapper.RolePermissionPreviewMapper;
import com.mdframe.forge.plugin.system.mapper.SysRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserMapper;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Subject;
import com.mdframe.forge.plugin.system.service.IClientService;
import com.mdframe.forge.plugin.system.service.IUserLoadService;
import com.mdframe.forge.plugin.system.service.impl.SystemAuthServiceImpl;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/** 限定可被预览的实际角色成员和成员所在的组织。 */
@Component
@RequiredArgsConstructor
public class RolePermissionPreviewSubjects {

    private final RolePermissionPreviewMapper members;
    private final SysRoleMapper roles;
    private final SysUserMapper users;
    private final IUserLoadService userLoader;
    private final IClientService clients;

    public List<Subject> list(Long roleId, String keyword) {
        Long tenantId = requireRole(roleId);
        return members.selectSubjects(new Page<>(1, 40, false), tenantId, roleId, keyword);
    }

    public LoginUser load(Long roleId, RolePermissionPreviewQuery query) {
        Long tenantId = requireRole(roleId);
        if (members.selectSubject(tenantId, roleId, query.userId(), query.orgId()) == null) {
            throw new BusinessException("所选成员在该组织没有此角色的有效授权");
        }
        LoginUser subject = userLoader.loadUserByUserId(query.userId(), tenantId, query.orgId());
        if (!Objects.equals(tenantId, subject.getTenantId())
                || !Objects.equals(query.orgId(), subject.getActiveOrgId())
                || subject.isAdmin() || subject.isTenantAdmin()
                || !EnableStatus.ENABLED.matches(subject.getUserStatus())
                || !subject.getRoleIds().contains(roleId)) {
            throw new BusinessException("成员授权已变化，请重新选择");
        }
        checkClient(subject, query.clientCode());
        subject.setUserClient(query.clientCode());
        return subject;
    }

    private Long requireRole(Long roleId) {
        LoginUser actor = SessionHelper.getLoginUser();
        if (actor == null || actor.getTenantId() == null || !(actor.isAdmin() || actor.isTenantAdmin())) {
            throw new BusinessException("当前账号无权预览角色生效权限");
        }
        SysRole role = roles.selectById(roleId);
        if (role == null || !Objects.equals(actor.getTenantId(), role.getTenantId())
                || !EnableStatus.ENABLED.matches(role.getRoleStatus())) {
            throw new BusinessException("当前租户下没有此启用角色");
        }
        return actor.getTenantId();
    }

    private void checkClient(LoginUser subject, String clientCode) {
        SysClient client = clients.getByCode(clientCode);
        if (client == null || !EnableStatus.ENABLED.matches(client.getStatus())) {
            throw new BusinessException("该客户端未启用");
        }
        // 用户主档的归属租户可能不同。加载主档前已校验当前工作区的实际组织授权。
        SysUser user = TenantContextHolder.executeIgnore(() -> users.selectById(subject.getUserId()));
        if (user == null || !SystemAuthServiceImpl.isClientAllowed(user.getAllowedClients(), clientCode)) {
            throw new BusinessException("该账号未授权此客户端登录");
        }
    }
}
