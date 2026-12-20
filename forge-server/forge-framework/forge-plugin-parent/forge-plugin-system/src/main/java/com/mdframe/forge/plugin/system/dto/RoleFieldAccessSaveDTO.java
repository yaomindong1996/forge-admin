package com.mdframe.forge.plugin.system.dto;

import com.mdframe.forge.starter.datascope.model.FieldAccessLevel;
import com.mdframe.forge.starter.datascope.model.RoleFieldAccess.MaskType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RoleFieldAccessSaveDTO(
        @NotNull Long roleId,
        @NotBlank @Size(max = 128) String objectCode,
        @NotEmpty List<@NotNull @Valid Change> changes) {

    public record Change(@NotBlank @Size(max = 128) String fieldCode,
                         @NotNull FieldAccessLevel level,
                         MaskType maskRule,
                         @Size(max = 64) String maskPattern) { }
}
