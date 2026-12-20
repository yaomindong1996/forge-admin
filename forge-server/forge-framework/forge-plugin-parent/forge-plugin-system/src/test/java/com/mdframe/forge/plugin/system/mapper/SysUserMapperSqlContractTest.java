package com.mdframe.forge.plugin.system.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SysUserMapperSqlContractTest {

    @Test
    void userListDisplayNamesMustUsePortableDetailQueries() throws IOException {
        String xml = Files.readString(Path.of("src/main/resources/mapper/SysUserMapper.xml"));
        String page = statement(xml, "selectUserPage");
        String export = statement(xml, "selectExportList");

        assertFalse(page.contains("GROUP_CONCAT"), "selectUserPage must not use MySQL GROUP_CONCAT");
        assertFalse(export.contains("GROUP_CONCAT"), "selectExportList must not use MySQL GROUP_CONCAT");
        assertFalse(xml.contains("GROUP_CONCAT"), "SysUserMapper must not use GROUP_CONCAT");

        assertTrue(xml.contains("selectTenantNameLabels"));
        assertTrue(xml.contains("selectOrgNameLabels"));
        assertTrue(xml.contains("selectPostNameLabels"));
        assertFalse(page.contains("GROUP BY sut.user_id"), "selectUserPage must not aggregate the whole user-tenant table");
        assertFalse(page.contains("GROUP BY uo.user_id"), "selectUserPage must not aggregate the whole user-org table");
        assertFalse(page.contains("GROUP BY up.user_id"), "selectUserPage must not aggregate the whole user-post table");
    }

    @Test
    void userListMustSortAdminUserTypesFirst() throws IOException {
        String xml = Files.readString(Path.of("src/main/resources/mapper/SysUserMapper.xml"));
        String page = statement(xml, "selectUserPage");
        String export = statement(xml, "selectExportList");

        // 排序、显示和筛选共用同一个生效用户类型。
        for (String query : new String[] { page, export }) {
            assertTrue(query.contains("ORDER BY <include refid=\"Effective_User_Type\" />, u.create_time DESC"),
                    "user list must sort with the same effective user_type expression as displayed");
        }
        assertTrue(xml.contains("<include refid=\"Effective_User_Type\" /> AS user_type"));
        assertTrue(xml.contains("<include refid=\"Effective_User_Type\" /> = #{query.userType}"));
    }

    private String statement(String xml, String id) {
        String startToken = "<select id=\"" + id + "\"";
        int start = xml.indexOf(startToken);
        assertTrue(start >= 0, () -> "Missing mapper statement: " + id);
        int end = xml.indexOf("</select>", start);
        assertTrue(end > start, () -> "Unclosed mapper statement: " + id);
        return xml.substring(start, end);
    }
}
