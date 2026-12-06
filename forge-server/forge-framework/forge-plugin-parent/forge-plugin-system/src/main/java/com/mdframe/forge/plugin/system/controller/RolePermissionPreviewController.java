package com.mdframe.forge.plugin.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewFacade;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewQuery;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Subject;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewSubjects;
import com.mdframe.forge.starter.core.annotation.crypto.ApiDecrypt;
import com.mdframe.forge.starter.core.annotation.crypto.ApiEncrypt;
import com.mdframe.forge.starter.core.annotation.log.OperationLog;
import com.mdframe.forge.starter.core.domain.OperationType;
import com.mdframe.forge.starter.core.domain.RespInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/system/role/{roleId}/permission-preview")
@RequiredArgsConstructor
@SaCheckPermission("system:role:edit")
@ApiDecrypt
@ApiEncrypt
public class RolePermissionPreviewController {

    private final RolePermissionPreviewSubjects subjects;
    private final RolePermissionPreviewFacade preview;

    @GetMapping("/subjects")
    public RespInfo<List<Subject>> subjects(@PathVariable Long roleId,
                                            @RequestParam(defaultValue = "") @Size(max = 80) String keyword) {
        return RespInfo.success(subjects.list(roleId, keyword.trim()));
    }

    @GetMapping
    @OperationLog(module = "角色管理", type = OperationType.QUERY, desc = "预览角色生效权限")
    public RespInfo<RolePermissionPreviewResult> preview(@PathVariable Long roleId,
                                                         @Valid RolePermissionPreviewQuery query) {
        return RespInfo.success(preview.preview(roleId, query));
    }
}
