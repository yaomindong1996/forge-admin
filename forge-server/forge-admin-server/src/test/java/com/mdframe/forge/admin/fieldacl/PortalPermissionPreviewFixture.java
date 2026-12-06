package com.mdframe.forge.admin.fieldacl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.generator.controller.BusinessApplicationController;
import com.mdframe.forge.plugin.generator.domain.entity.AiBusinessApplicationVersion;
import com.mdframe.forge.plugin.generator.mapper.BusinessApplicationMapper;
import com.mdframe.forge.plugin.generator.mapper.BusinessApplicationVersionMapper;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessApplicationRuntimeService;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessApplicationService;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessApplicationSnapshotService;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessApplicationVersionService;
import com.mdframe.forge.plugin.generator.vo.businessapp.BusinessApplicationVO;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Configuration(proxyBeanMethods = false)
@Import(BusinessApplicationRuntimeService.class)
class PortalPermissionPreviewFixture {

    static final String PORTAL_RUNTIME = "/ai/business/application/portal/purchase-portal/runtime";
    static final String RESTRICTED_RUNTIME = "/ai/business/application/portal/restricted-portal/runtime";

    @Bean
    BusinessApplicationMapper portalApplications() {
        BusinessApplicationMapper applications = mock(BusinessApplicationMapper.class);
        when(applications.selectApplicationDetailByPublishedSlug(1L, "purchase-portal"))
                .thenReturn(application(101L, "purchase_portal"));
        when(applications.selectApplicationDetailByPublishedSlug(1L, "restricted-portal"))
                .thenReturn(application(102L, "restricted_portal"));
        return applications;
    }

    @Bean
    BusinessApplicationService portalApplicationService() {
        return new BusinessApplicationService(null, null, null, null, null);
    }

    @Bean
    BusinessApplicationVersionMapper portalVersions() {
        BusinessApplicationVersionMapper versions = mock(BusinessApplicationVersionMapper.class);
        when(versions.selectVersion(1L, 101L, 1)).thenReturn(version(101L, "purchase_portal", "purchase-portal", 11));
        when(versions.selectVersion(1L, 102L, 1)).thenReturn(version(102L, "restricted_portal", "restricted-portal", 12));
        return versions;
    }

    @Bean
    BusinessApplicationSnapshotService portalSnapshots(ObjectMapper json, BusinessApplicationService apps) {
        return new BusinessApplicationSnapshotService(json, apps, null, null, null, null, null, null, null, null);
    }

    @Bean
    BusinessApplicationVersionService portalVersionService(BusinessApplicationService apps,
                                                          BusinessApplicationMapper mapper,
                                                          BusinessApplicationSnapshotService snapshots) {
        return new BusinessApplicationVersionService(apps, mapper, snapshots, null);
    }

    @Bean
    BusinessApplicationController portalController(BusinessApplicationService apps, BusinessApplicationVersionService versions,
                                                    BusinessApplicationRuntimeService runtime) {
        return new BusinessApplicationController(apps, null, null, null, null, null, null, null, null, null,
                versions, null, null, null, runtime, null, null);
    }

    private static BusinessApplicationVO application(long id, String code) {
        BusinessApplicationVO application = new BusinessApplicationVO();
        application.setId(id);
        application.setApplicationCode(code);
        application.setApplicationName("尚未发布的门户草稿");
        application.setStatus(EnableStatus.ENABLED.getCode());
        application.setLastPublishVersion(1);
        return application;
    }

    private static AiBusinessApplicationVersion version(long id, String code, String slug, int roleId) {
        AiBusinessApplicationVersion version = new AiBusinessApplicationVersion();
        version.setApplicationId(id);
        version.setVersionNo(1);
        version.setSnapshotJson("""
                {"application":{
                  "id":%s,"applicationCode":"%s","portalSlug":"%s","applicationName":"采购门户","status":1,
                  "portalConfig":{"permission":{"visibility":"roles","roleIds":[%s]}},
                  "options":{"inAppBuilder":{
                    "homePageId":"page_purchase",
                    "nodes":[{"id":"page_purchase","type":"page","title":"采购概览","pageType":"custom"},
                             {"id":"page_private","type":"page","title":"采购内部页","pageType":"custom"},
                             {"id":"page_mobile","type":"page","mountTarget":"MOBILE",
                              "title":"移动采购概览","pageType":"object","objectRef":{"objectId":43}}],
                    "pages":{"page_purchase":{"layout":{"gridLayout":{"items":[
                      {"id":"purchases","blockType":"AiCrudPage","props":{
                        "objectRef":{"objectId":43},"title":"采购登记","showExport":true}},
                      {"id":"box","blockType":"box-layout","children":[{"id":"check","blockType":"AiCrudPage","props":{
                        "objectRef":{"objectCode":"purchase_record"},"title":"采购查询","showExport":false}}]},
                      {"id":"create","blockType":"business-form","props":{
                        "runtimeObjectRef":{"configKey":"preview_purchase"},"title":"录入采购单"}}
                    ]}}},"page_private":{"layout":{"items":[]}},"page_mobile":{"layout":{"items":[]}}}
                  }}
                },"objects":[{"objectId":43,"objectCode":"purchase_record","objectName":"采购登记",
                               "configKey":"preview_purchase"}],"entries":[]}
                """.formatted(id, code, slug, roleId));
        return version;
    }
}
