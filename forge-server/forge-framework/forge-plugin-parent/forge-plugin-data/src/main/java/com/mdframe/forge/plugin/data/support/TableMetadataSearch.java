package com.mdframe.forge.plugin.data.support;

final class TableMetadataSearch {

    private TableMetadataSearch() {
    }

    static boolean hasKeyword(String keyword) {
        return keyword != null && !keyword.isEmpty();
    }

    /** LIKE 通配符按字面量处理，避免关键字里的 % / _ 扩大匹配。 */
    static String toContainsPattern(String keyword) {
        String escaped = keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
