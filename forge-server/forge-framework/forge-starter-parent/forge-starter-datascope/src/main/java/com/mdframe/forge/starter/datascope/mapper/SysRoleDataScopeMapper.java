package com.mdframe.forge.starter.datascope.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mdframe.forge.starter.datascope.entity.SysRoleDataScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Set;

/**
 * 角色-自定义数据权限Mapper
 */
@Mapper
public interface SysRoleDataScopeMapper extends BaseMapper<SysRoleDataScope> {

    Set<Long> selectOrgIdsByRoleIds(@Param("roleIds") List<Long> roleIds);
    
    /**
     * 按角色及租户读取组织选择。
     */
    List<SysRoleDataScope> selectSelections(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    int deleteSelections(@Param("tenantId") Long tenantId, @Param("roleId") Long roleId);

    /**
     * 查询全部角色自定义数据权限，用于构建平台元数据快照。
     */
    List<SysRoleDataScope> selectAllRoleDataScopes();
}
