package com.mdframe.forge.starter.datascope.model;

import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;

import java.util.List;

/** 一次数据范围解析及其用于权限预览的来源。 */
public record DataScopeResolution(DataScopeContext context, List<Source> sources) {

    public DataScopeResolution {
        sources = List.copyOf(sources);
    }

    public enum Kind {
        ROLE_DEFAULT,
        PAGE_OVERRIDE,
        USER_TYPE,
        PERSONAL_FALLBACK,
        PAGE_POLICY
    }

    public record Source(Kind kind, Long roleId, DataScopeType roleDefaultScope) {
        public Source(Kind kind) {
            this(kind, null, null);
        }
    }
}
