package com.mdframe.forge.plugin.system.permissionpreview;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RolePermissionPreviewQuery(
        @NotNull @Positive Long userId,
        @NotNull @Positive Long orgId,
        @NotNull @Positive Long resourceId,
        @NotBlank @Size(max = 50) String clientCode) {
}
