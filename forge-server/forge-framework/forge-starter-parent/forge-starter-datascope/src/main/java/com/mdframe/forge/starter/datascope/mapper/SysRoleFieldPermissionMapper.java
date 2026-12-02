package com.mdframe.forge.starter.datascope.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mdframe.forge.starter.datascope.entity.SysRoleFieldPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysRoleFieldPermissionMapper extends BaseMapper<SysRoleFieldPermission> {

    List<SysRoleFieldPermission> selectAllActive();

    List<SysRoleFieldPermission> selectByObject(@Param("tenantId") Long tenantId,
                                                @Param("objectCode") String objectCode);

    List<SysRoleFieldPermission> selectByRoleAndObject(@Param("tenantId") Long tenantId,
                                                         @Param("objectCode") String objectCode,
                                                         @Param("roleId") Long roleId);

    int updateRoleAccess(@Param("grant") SysRoleFieldPermission grant);

    int logicalDeleteByObject(@Param("tenantId") Long tenantId,
                              @Param("objectCode") String objectCode,
                              @Param("updateBy") Long updateBy);

    int insertBatch(@Param("list") List<SysRoleFieldPermission> list);
}
