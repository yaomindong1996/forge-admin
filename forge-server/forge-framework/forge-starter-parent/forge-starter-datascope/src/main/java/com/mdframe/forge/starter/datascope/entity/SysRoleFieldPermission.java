package com.mdframe.forge.starter.datascope.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mdframe.forge.starter.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色对受限字段的明文查看 / 编辑授权。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role_field_permission")
public class SysRoleFieldPermission extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long roleId;

    private String objectCode;

    private String fieldCode;

    /** 1 可看明文，0 否 */
    private Integer canView;

    /** 1 可写，0 否 */
    private Integer canEdit;

    @TableLogic(value = "0", delval = "id")
    private Long delFlag;
}
