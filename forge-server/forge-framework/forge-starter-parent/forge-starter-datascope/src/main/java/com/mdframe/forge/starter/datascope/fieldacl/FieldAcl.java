package com.mdframe.forge.starter.datascope.fieldacl;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明业务对象编码，启用通用字段级权限（读裁剪/打码、写剔除）。
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface FieldAcl {

    /**
     * 业务对象编码，对应 sys_field_access_policy.object_code。
     */
    String objectCode();

    /** 配置台显示名。省略时沿用已有配置的业务对象编码。 */
    String label() default "";

    /** 角色授权工作台中的菜单组件，例如 employee/index。 */
    String pageComponent() default "";

    Field[] fields() default {};

    @Target({})
    @Retention(RetentionPolicy.RUNTIME)
    @interface Field {
        String code();
        String label();
        String type() default "";
        boolean required() default false;
        String[] aliases() default {};
    }
}
