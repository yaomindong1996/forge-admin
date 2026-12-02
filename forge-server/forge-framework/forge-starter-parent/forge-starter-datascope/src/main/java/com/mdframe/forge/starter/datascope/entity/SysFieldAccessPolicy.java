package com.mdframe.forge.starter.datascope.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mdframe.forge.starter.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 字段访问策略（OPEN/RESTRICTED + 无权限 HIDE/MASK）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_field_access_policy")
public class SysFieldAccessPolicy extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String objectCode;

    private String fieldCode;

    /** OPEN / RESTRICTED */
    private String mode;

    /** HIDE / MASK */
    private String unauthorizedAction;

    /** PHONE / ID_CARD / EMAIL / NAME / BANK_CARD / ALL_STAR / CUSTOM */
    private String maskRule;

    private String maskPattern;

    private String fieldLabel;

    private String remark;

    @TableLogic(value = "0", delval = "id")
    private Long delFlag;
}
