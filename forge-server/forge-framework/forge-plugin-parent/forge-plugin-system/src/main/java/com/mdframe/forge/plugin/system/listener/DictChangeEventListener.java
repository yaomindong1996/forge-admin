package com.mdframe.forge.plugin.system.listener;

import com.mdframe.forge.plugin.system.constant.WorkspaceDictTypes;
import com.mdframe.forge.plugin.system.service.ISysDictDataService;
import com.mdframe.forge.plugin.system.service.TenantBaseDataBootstrapService;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class DictChangeEventListener {

    private final ISysDictDataService dictDataService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDictChange(DictChangeEvent event) {
        // 目标租户可能不同于操作者。模板选项的修改也会影响使用默认值的租户。
        // TENANT 作用域缓存键依赖当前身份；引导写的是 targetTenant，必须切到该租户再清。
        Runnable clearAll = dictDataService::clearDictDataCache;
        if (event.getTenantId() != null) {
            TenantContextHolder.executeWithTenant(event.getTenantId(), clearAll);
            return;
        }
        if (TenantBaseDataBootstrapService.DEFAULT_TENANT_ID.equals(TenantContextHolder.getTenantId())
                && event.getDictTypes().stream().anyMatch(WorkspaceDictTypes::hasTemplateOptions)) {
            clearAll.run();
            return;
        }
        for (String dictType : event.getDictTypes()) {
            dictDataService.clearDictDataCache(dictType);
        }
    }
}
