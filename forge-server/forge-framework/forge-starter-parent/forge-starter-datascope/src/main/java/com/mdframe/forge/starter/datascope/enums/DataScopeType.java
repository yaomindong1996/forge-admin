package com.mdframe.forge.starter.datascope.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 数据权限范围。可配置类型的编码与角色字典一致。
 */
@Getter
@AllArgsConstructor
public enum DataScopeType {
    
    /**
     * 全部数据权限
     */
    ALL(1, "全部数据权限"),
    
    /**
     * 本人数据权限
     */
    SELF(DataScopeType.ROLE_SELF_CODE, "本人数据权限"),
    
    /**
     * 本组织数据权限
     */
    ORG(3, "本组织数据权限"),
    
    /**
     * 本组织及子组织数据权限
     */
    ORG_AND_CHILD(4, "本组织及子组织数据权限"),
    
    /**
     * 角色指定组织的数据权限。
     */
    CUSTOM(8, "自定义组织数据权限"),
    
    /**
     * 租户全部数据权限
     */
    TENANT_ALL(2, "租户全部数据权限"),

    /**
     * 本行政区划数据权限
     * 按用户所属行政区划（regionCode）过滤：
     * - 省级(level=1)：不限制（等同 ALL）
     * - 市级及以下：匹配本级编码 + 其直接下级区划（由平台主库快照提前解析）
     * 支持可选的用户表 area_code 联合 OR 条件
     */
    REGION(7, "本行政区划数据权限"),

    /** 多个实际范围的组合，仅用于运行时和生效预览。 */
    COMBINED(null, "组合数据范围");

    /** 角色字典中的个人数据编码。 */
    public static final int ROLE_SELF_CODE = 5;
    private static final int LEGACY_TENANT_ALL_CODE = 6;

    private final Integer code;
    private final String description;
    
    /**
     * 按标准角色字典编码获取类型。
     */
    public static DataScopeType getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (DataScopeType type : values()) {
            if (code.equals(type.getCode())) {
                return type;
            }
        }
        return null;
    }

    /**
     * 解释已选中的角色范围，兼容租户旧编码。
     */
    public static DataScopeType getByRoleDataScope(Integer code) {
        if (Integer.valueOf(LEGACY_TENANT_ALL_CODE).equals(code)) {
            return TENANT_ALL;
        }
        return getByCode(code);
    }

    /** @deprecated 使用 {@link #getByRoleDataScope(Integer)} 解析角色范围。 */
    @Deprecated
    public static DataScopeType getByRoleDataScope(Integer code, boolean hasCustomOrgIds) {
        return getByRoleDataScope(code);
    }
}
