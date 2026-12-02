package com.mdframe.forge.starter.datascope.model;

/** 显式角色配置按声明顺序从严到宽。INHERIT 表示清除显式配置。 */
public enum FieldAccessLevel {
    HIDDEN,
    MASKED,
    READ_ONLY,
    EDITABLE,
    INHERIT
}
