package com.mdframe.forge.plugin.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class FieldPermissionSaveDTO {

    @NotBlank(message = "objectCode 不能为空")
    private String objectCode;

    private List<FieldPolicyItem> policies = new ArrayList<>();

    private List<RoleGrantItem> roleGrants = new ArrayList<>();

    @Data
    public static class FieldPolicyItem {
        @NotBlank
        private String fieldCode;
        private String fieldLabel;
        /** OPEN / RESTRICTED */
        private String mode = "RESTRICTED";
        /** HIDE / MASK */
        private String unauthorizedAction = "HIDE";
        private String maskRule;
        private String maskPattern;
        private String remark;
    }

    @Data
    public static class RoleGrantItem {
        private Long roleId;
        @NotBlank
        private String fieldCode;
        private Integer canView = 1;
        private Integer canEdit = 0;
    }
}
