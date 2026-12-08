package com.mdframe.forge.plugin.system.permissionpreview;

import com.mdframe.forge.plugin.system.entity.SysResource;
import com.mdframe.forge.plugin.system.mapper.SysResourceMapper;
import com.mdframe.forge.plugin.system.mapper.SysRoleMapper;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Action;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Field;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.PageAccess;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Role;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Scope;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.ScopeSource;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Section;
import com.mdframe.forge.plugin.system.service.ISysResourceService;
import com.mdframe.forge.starter.auth.domain.UserResourceTreeVO;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeComposition;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclCatalog;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Source;
import com.mdframe.forge.starter.datascope.model.FieldAccessLevel;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider.Preview;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class RolePermissionPreviewFacade {

    private static final int PAGE_RESOURCE = 2;

    private final RolePermissionPreviewSubjects subjects;
    private final SysResourceMapper resourceMapper;
    private final SysRoleMapper roleMapper;
    private final ISysResourceService resources;
    private final PageOperationAccess operations;
    private final RegisteredPagePermissionPreview registeredPages;
    private final FieldAclCatalog fieldCatalog;
    private final IFieldPermissionService fieldPermissions;
    private final ObjectProvider<IDataScopeService> dataScopes;
    private final List<PermissionPreviewBinding> bindings;
    private final List<RuntimePagePermissionPreviewProvider> runtimeProviders;

    public RolePermissionPreviewResult preview(Long roleId, RolePermissionPreviewQuery query) {
        LoginUser subject = subjects.load(roleId, query);
        SysResource resource = requirePage(query);
        List<Role> roles = roleMapper.selectByIds(subject.getRoleIds()).stream()
                .map(role -> new Role(role.getId(), role.getRoleName())).toList();
        PageAccess page = previewPageAccess(subject, resource.getId());
        PermissionPreviewBinding binding = bindings.stream()
                .filter(item -> item.component().equals(FieldAclCatalog.normalizeComponent(resource.getComponent())))
                .findFirst().orElse(null);
        if (binding != null) {
            return new RolePermissionPreviewResult(resource.getResourceName(), subject.getActiveOrgName(), roles,
                    page, previewActions(subject, page, binding), previewScope(subject, binding, roles),
                    previewFields(subject, roles, binding.objectCode()));
        }
        return runtimeProviders.stream().flatMap(provider -> provider.resolve(resource.getPath(), subject).stream())
                .findFirst().map(runtime -> previewRuntime(subject, resource, roles, page, runtime))
                .orElseGet(() -> previewRegisteredPage(subject, resource, roles, page));
    }

    private RolePermissionPreviewResult previewRegisteredPage(LoginUser subject, SysResource resource, List<Role> roles,
                                                               PageAccess page) {
        FieldAclCatalog.Target target = fieldCatalog.findCodePageTarget(resource.getComponent());
        List<Field> fields = target == null ? List.of() : previewFields(subject, roles, target.objectCode());
        return new RolePermissionPreviewResult(resource.getResourceName(), subject.getActiveOrgName(), roles, page,
                registeredPages.actions(resource, subject, page),
                new Scope("UNREGISTERED", "该页面的数据范围由业务查询决定"), fields);
    }

    private RolePermissionPreviewResult previewRuntime(LoginUser subject, SysResource resource, List<Role> roles,
                                                        PageAccess page, Preview runtime) {
        PageAccess entry = previewRuntimeEntry(subject, page, runtime.entry());
        String pageName = StringUtils.defaultIfBlank(runtime.pageName(), resource.getResourceName());
        if (runtime.entry() != null && !entry.accessible()) {
            return new RolePermissionPreviewResult(pageName, subject.getActiveOrgName(), roles, entry,
                    List.of(), new Scope("UNAVAILABLE", entry.reason()), List.of());
        }
        List<Section> sections = runtime.sections().stream()
                .map(section -> previewRuntimeSection(subject, roles, entry, section)).toList();
        if (sections.size() == 1) {
            Section section = sections.get(0);
            return new RolePermissionPreviewResult(pageName, subject.getActiveOrgName(), roles, entry,
                    section.actions(), section.dataScope(), section.fields(), sections);
        }
        Scope summary = new Scope("PAGE", StringUtils.defaultIfBlank(runtime.note(), "按业务区块查看数据范围"));
        return new RolePermissionPreviewResult(pageName, subject.getActiveOrgName(), roles, entry,
                List.of(), summary, List.of(), sections);
    }

    private Section previewRuntimeSection(LoginUser subject, List<Role> roles, PageAccess page,
                                          RuntimePagePermissionPreviewProvider.Section section) {
        String entryRestriction = runtimeEntryRestriction(subject, page, section.renderPath());
        List<Action> actions = section.operations().stream().map(operation -> {
            String reason = StringUtils.firstNonBlank(entryRestriction, operation.unavailableReason());
            if (reason != null) {
                return new Action(operation.key(), operation.label(), false, reason);
            }
            if (operation.permissions().stream().anyMatch(permission -> !runtimePermission(subject, permission))) {
                return new Action(operation.key(), operation.label(), false, "未授予此操作");
            }
            if (operation.prerequisites().stream().anyMatch(api -> !operations.canCallApi(subject, api.path(), api.method()))) {
                return new Action(operation.key(), operation.label(), false, "依赖接口权限未授权");
            }
            return operations.resolveSessionOperation(subject, new PermissionPreviewBinding.Action(
                    operation.key(), operation.label(), operation.method(), operation.path(),
                    null, operation.condition()));
        }).toList();
        Scope scope = new Scope(section.scope().type(), section.scope().description(),
                previewSources(section.scope().sources(), roles));
        return new Section(section.key(), section.title(), scope, actions,
                previewFields(subject, roles, section.fieldTargetCode()));
    }

    private boolean runtimePermission(LoginUser subject, String permission) {
        return "h5".equals(subject.getUserClient()) ? operations.hasButtonPermission(subject, permission)
                : operations.hasSessionPermission(subject, permission);
    }

    private PageAccess previewRuntimeEntry(LoginUser subject, PageAccess page,
                                           RuntimePagePermissionPreviewProvider.Entry entry) {
        if (entry == null || !page.accessible()) {
            return page;
        }
        String reason = entry.unavailableReason();
        if (StringUtils.isNotBlank(entry.permission()) && !operations.hasSessionPermission(subject, entry.permission())) {
            reason = "未授予应用门户的访问权限";
        } else if (StringUtils.isNotBlank(entry.path()) && !operations.canCallApi(subject, entry.path(), "GET")) {
            reason = StringUtils.isBlank(entry.permission()) ? "未授予页面配置的接口权限" : "未授予应用门户的运行接口权限";
        }
        return reason == null ? page : new PageAccess(false, page.shownInMenu(), reason);
    }

    private String runtimeEntryRestriction(LoginUser subject, PageAccess page, String renderPath) {
        if (!page.accessible()) {
            return page.reason();
        }
        if (StringUtils.isNotBlank(renderPath) && !operations.canCallApi(subject, renderPath, "GET")) {
            return "未授予页面配置的接口权限";
        }
        return null;
    }

    private SysResource requirePage(RolePermissionPreviewQuery query) {
        SysResource resource = resourceMapper.selectById(query.resourceId());
        if (resource == null || !Objects.equals(resource.getResourceType(), PAGE_RESOURCE)
                || !StringUtils.defaultIfBlank(resource.getClientCode(), "pc").equals(query.clientCode())
                || !resources.selectCurrentUserResourceIds(query.clientCode()).contains(resource.getId())) {
            throw new BusinessException("请选择当前客户端的业务页面");
        }
        return resource;
    }

    private PageAccess previewPageAccess(LoginUser subject, Long pageId) {
        if (Boolean.TRUE.equals(subject.getForcePasswordChange())) {
            return new PageAccess(false, false, "成员完成密码修改后才能访问业务页面");
        }
        PageAccess page = findPage(resources.selectUserMenuTree(subject), pageId, true);
        return page == null ? new PageAccess(false, false, "当前角色、菜单状态或租户套餐限制了此入口") : page;
    }

    private PageAccess findPage(List<UserResourceTreeVO> nodes, Long pageId, boolean parentVisible) {
        if (nodes == null) {
            return null;
        }
        for (UserResourceTreeVO node : nodes) {
            boolean visible = parentVisible && !EnableStatus.DISABLED.matches(node.getVisible())
                    && !EnableStatus.DISABLED.matches(node.getMenuStatus());
            if (Objects.equals(node.getId(), pageId)) {
                return new PageAccess(true, visible, visible ? "已授权，可从菜单进入" : "已授权，导航中隐藏");
            }
            PageAccess child = findPage(node.getChildren(), pageId, visible);
            if (child != null) {
                return child;
            }
        }
        return null;
    }

    private List<Action> previewActions(LoginUser subject, PageAccess page, PermissionPreviewBinding binding) {
        return binding.actions().stream().map(action -> page.accessible()
                ? operations.resolve(subject, action)
                : new Action(action.key(), action.label(), false, page.reason())).toList();
    }

    private Scope previewScope(LoginUser subject, PermissionPreviewBinding binding, List<Role> roles) {
        IDataScopeService service = dataScopes.getIfAvailable();
        SysDataScopeConfig config = service == null ? null : service.getDataScopeConfig(binding.mapperMethod());
        if (config == null || !EnableStatus.ENABLED.matches(config.getEnabled())) {
            return new Scope("UNCONFIGURED", "页面查询未启用角色数据范围");
        }
        DataScopeResolution resolution = service.explainUserDataScope(subject, config.getResourceCode());
        DataScopeContext context = resolution.context();
        if (context == null) {
            return new Scope("UNCONFIGURED", "角色数据范围无法解析");
        }
        DataScopeType type = context.resolveScopeType();
        if (type == null) {
            return new Scope("UNCONFIGURED", "角色数据范围无法解析");
        }
        List<ScopeSource> sources = previewSources(resolution.sources(), roles);
        DataScopeComposition composition = context.getComposition();
        if (composition != null) {
            String issue = composition.regionConfigurationIssue(context.getRegionCode(), config.getRegionCodeColumn());
            return issue == null ? new Scope(type.name(), composition.describe(), sources)
                    : new Scope("UNAVAILABLE", issue, sources);
        }
        return new Scope(type.name(), scopeDescription(type, subject.getActiveOrgName()), sources);
    }

    private String scopeDescription(DataScopeType type, String organization) {
        return switch (type) {
            case ALL, TENANT_ALL -> "当前租户内的记录";
            case SELF -> "仅本人记录";
            case ORG -> "仅查看" + organization + "的记录";
            case ORG_AND_CHILD -> organization + " 及下级组织的记录";
            case CUSTOM -> "角色指定组织的记录";
            case REGION -> "按成员行政区划和页面规则查询";
            case COMBINED -> type.getDescription();
        };
    }

    private List<ScopeSource> previewSources(List<Source> sources, List<Role> roles) {
        if (sources.isEmpty()) {
            return List.of();
        }
        Map<Long, String> roleNames = roles.stream().collect(Collectors.toMap(Role::id, Role::name));
        return sources.stream().map(source -> new ScopeSource(source.kind(), source.roleId(),
                roleNames.get(source.roleId()), source.roleDefaultScope())).toList();
    }

    private List<Field> previewFields(LoginUser subject, List<Role> roles, String objectCode) {
        if (StringUtils.isBlank(objectCode)) {
            return List.of();
        }
        FieldAclCatalog.Target target = fieldCatalog.findTarget(subject.getTenantId(), objectCode);
        if (target == null) {
            return List.of();
        }
        FieldAclDecision decision = fieldPermissions.resolve(subject.getTenantId(), objectCode, subject.getRoleIds());
        Map<Long, Role> roleById = roles.stream().collect(Collectors.toMap(Role::id, Function.identity()));
        Map<String, List<String>> grants = fieldPermissions.listRolePermissions(subject.getTenantId(), objectCode)
                .stream().filter(grant -> roleById.containsKey(grant.getRoleId()))
                .collect(Collectors.groupingBy(grant -> grant.getFieldCode(),
                        Collectors.mapping(grant -> roleById.get(grant.getRoleId()).name(), Collectors.toList())));
        return target.fields().stream().map(field -> new Field(field.code(), field.label(),
                fieldLevel(decision, field.code()), grants.getOrDefault(field.code(), List.of()))).toList();
    }

    private static FieldAccessLevel fieldLevel(FieldAclDecision decision, String field) {
        if (decision.isHidden(field)) {
            return FieldAccessLevel.HIDDEN;
        }
        if (decision.isMasked(field)) {
            return FieldAccessLevel.MASKED;
        }
        if (decision.getReadonlyFields().contains(field)) {
            return FieldAccessLevel.READ_ONLY;
        }
        return decision.canEdit(field) ? FieldAccessLevel.EDITABLE : FieldAccessLevel.INHERIT;
    }
}
