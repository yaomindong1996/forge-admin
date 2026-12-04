package com.mdframe.forge.plugin.system.service;

import com.mdframe.forge.plugin.system.entity.SysResource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TenantPackageResourceGrantTest {

    @Test
    void expandsAncestorsAndOperationsWithoutSiblingMenus() {
        List<SysResource> resources = List.of(
                resource(1L, 1, 0L),
                resource(100L, 1, 1L),
                resource(101L, 2, 100L),
                resource(201L, 3, 101L),
                resource(202L, 4, 201L),
                resource(102L, 2, 100L),
                resource(203L, 3, 102L));

        Set<Long> grant = TenantPackageResourceGrant.expand(List.of(101L), resources);

        assertThat(grant).containsExactlyInAnyOrder(1L, 100L, 101L, 201L, 202L);
    }

    @Test
    void ignoresUnknownIdsAndEmptyWhitelist() {
        List<SysResource> resources = List.of(resource(101L, 2, 0L), resource(201L, 3, 101L));

        assertThat(TenantPackageResourceGrant.expand(List.of(999L), resources)).isEmpty();
        assertThat(TenantPackageResourceGrant.expand(List.of(), resources)).isEmpty();
        assertThat(TenantPackageResourceGrant.expand(null, resources)).isEmpty();
    }

    private static SysResource resource(Long id, int type, Long parentId) {
        SysResource resource = new SysResource();
        resource.setId(id);
        resource.setResourceType(type);
        resource.setParentId(parentId);
        return resource;
    }
}
