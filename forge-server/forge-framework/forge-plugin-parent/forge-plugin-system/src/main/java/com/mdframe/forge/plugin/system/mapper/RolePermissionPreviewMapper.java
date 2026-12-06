package com.mdframe.forge.plugin.system.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mdframe.forge.plugin.system.entity.SysResource;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Subject;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface RolePermissionPreviewMapper {

    List<SysResource> selectPageOperations(@Param("tenantId") Long tenantId, @Param("pageId") Long pageId,
                                           @Param("clientCode") String clientCode);

    List<Subject> selectSubjects(Page<Subject> page, @Param("tenantId") Long tenantId,
                                 @Param("roleId") Long roleId, @Param("keyword") String keyword);

    Subject selectSubject(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId,
                          @Param("userId") Long userId, @Param("orgId") Long orgId);
}
