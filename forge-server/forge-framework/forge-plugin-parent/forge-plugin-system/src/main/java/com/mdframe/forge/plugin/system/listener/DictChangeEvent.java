package com.mdframe.forge.plugin.system.listener;

import org.springframework.context.ApplicationEvent;

import java.util.Set;

public class DictChangeEvent extends ApplicationEvent {

    private final Set<String> dictTypes;
    private final Long tenantId;

    public DictChangeEvent(Object source, Set<String> dictTypes) {
        this(source, dictTypes, null);
    }

    public DictChangeEvent(Object source, String dictType) {
        this(source, Set.of(dictType));
    }

    public DictChangeEvent(Object source, Set<String> dictTypes, Long tenantId) {
        super(source);
        this.dictTypes = Set.copyOf(dictTypes);
        this.tenantId = tenantId;
    }

    public Set<String> getDictTypes() {
        return dictTypes;
    }

    public Long getTenantId() {
        return tenantId;
    }
}
