package com.mdframe.forge.starter.datascope.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mdframe.forge.starter.core.domain.BaseEntity;
import com.mdframe.forge.starter.datascope.model.FieldAccessLevel;
import com.mdframe.forge.starter.datascope.model.RoleFieldAccess.MaskType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色字段级别及存量明文查看、编辑授权。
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

    private FieldAccessLevel accessLevel;

    private MaskType maskRule;

    private String maskPattern;

    @TableLogic(value = "0", delval = "id")
    private Long delFlag;
}
