package com.mdframe.forge.plugin.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import com.mdframe.forge.plugin.system.dto.SysResourceDTO;
import com.mdframe.forge.plugin.system.dto.SysResourceQuery;
import com.mdframe.forge.plugin.system.entity.SysResource;
import com.mdframe.forge.starter.auth.domain.UserResourceTreeVO;
import com.mdframe.forge.starter.core.session.LoginUser;

import java.util.List;

/**
 * 资源Service接口
 */
public interface ISysResourceService extends IService<SysResource> {

    /**
     * 分页查询资源列表
     *
     * @param query 查询条件
     * @return 资源分页列表
     */
    IPage<SysResource> selectResourcePage(SysResourceQuery query);

    /**
     * 查询资源树形列表
     *
     * @param query 查询条件
     * @return 资源列表
     */
    List<SysResource> selectResourceTree(SysResourceQuery query);

    /**
     * 查询当前用户可分配的资源树。
     *
     * @param query 查询条件
     * @return 资源列表
     */
    List<SysResource> selectAssignableResourceTree(SysResourceQuery query);

    /**
     * 根据ID查询资源详情
     *
     * @param id 资源ID
     * @return 资源详情
     */
    SysResource selectResourceById(Long id);

    /**
     * 新增资源
     *
     * @param dto 资源信息
     * @return 是否成功
     */
    boolean insertResource(SysResourceDTO dto);

    /**
     * 修改资源
     *
     * @param dto 资源信息
     * @return 是否成功
     */
    boolean updateResource(SysResourceDTO dto);

    /**
     * 删除资源
     *
     * @param id 资源ID
     * @return 是否成功
     */
    boolean deleteResourceById(Long id);

    /**
     * 批量删除资源
     *
     * @param ids 资源ID列表
     * @return 是否成功
     */
    boolean deleteResourceByIds(Long[] ids);

    /**
     * 批量迁移资源归属
     *
     * @param ids 资源ID列表
     * @param parentId 目标父级资源ID
     * @return 是否成功
     */
    boolean batchMigrateResources(List<Long> ids, Long parentId);

    /**
     * 查询当前用户的资源树（包含菜单和按钮权限）
     *
     * @return 用户资源树列表
     */
    List<UserResourceTreeVO> selectCurrentUserResourceTree();

    /**
     * 查询当前用户的菜单树（仅包含目录和菜单，不包含按钮）
     *
     * @return 用户菜单树列表
     */
    List<UserResourceTreeVO> selectCurrentUserMenuTree();

    List<UserResourceTreeVO> selectUserMenuTree(LoginUser loginUser);

    /**
     * 查询当前用户的权限标识列表（按钮权限）
     *
     * @return 权限标识列表
     */
    List<String> selectCurrentUserPermissions();

    List<String> selectUserPermissions(LoginUser loginUser);

    /**
     * 查询当前用户的资源ID列表
     *
     * @return 资源ID列表
     */
    List<Long> selectCurrentUserResourceIds();

    /**
     * 按授权目标客户端查询当前用户可分配的资源。
     * 未传客户端时与 {@link #selectCurrentUserResourceIds()} 相同。
     */
    List<Long> selectCurrentUserResourceIds(String clientCode);
}
