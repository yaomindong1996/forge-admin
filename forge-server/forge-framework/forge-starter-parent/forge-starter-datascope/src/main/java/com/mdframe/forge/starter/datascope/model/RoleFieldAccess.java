package com.mdframe.forge.starter.datascope.model;

/** 角色字段访问级别和可选脱敏覆盖。 */
public record RoleFieldAccess(FieldAccessLevel level, MaskType maskRule, String maskPattern) {

    public RoleFieldAccess {
        if (level != FieldAccessLevel.MASKED) {
            maskRule = null;
        }
        if (maskRule != MaskType.CUSTOM) {
            maskPattern = null;
        }
    }

    public enum MaskType {
        ALL_STAR, PHONE, ID_CARD, EMAIL, NAME, BANK_CARD, CUSTOM
    }
}
