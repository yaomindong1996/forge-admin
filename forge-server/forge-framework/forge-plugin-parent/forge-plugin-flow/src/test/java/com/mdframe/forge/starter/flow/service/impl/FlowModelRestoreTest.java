package com.mdframe.forge.starter.flow.service.impl;

import com.mdframe.forge.starter.core.context.LoginUserContextHolder;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.flow.entity.FlowModel;
import com.mdframe.forge.starter.flow.enums.FlowModelStatus;
import com.mdframe.forge.starter.flow.mapper.FlowModelMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FlowModelRestoreTest {

    @Test
    void restoreWritesDelFlagThroughDedicatedUpdate() {
        FlowModelMapper mapper = mock(FlowModelMapper.class);
        FlowModel deleted = deletedModel();
        when(mapper.selectByModelKeyAndTenantIdIncludingDeleted("market_expense_approval", 1L))
                .thenReturn(deleted);
        when(mapper.restoreSoftDeleted(any(FlowModel.class))).thenReturn(1);

        FlowModel incoming = new FlowModel();
        incoming.setModelKey("market_expense_approval");
        incoming.setModelName("费用报销");
        incoming.setBpmnXml("<definitions/>");

        FlowModel restored = restore(mapper, incoming);

        assertThat(restored.getDelFlag()).isZero();
        assertThat(restored.getStatus()).isEqualTo(FlowModelStatus.DESIGNING.getCode());
        ArgumentCaptor<FlowModel> saved = ArgumentCaptor.forClass(FlowModel.class);
        verify(mapper).restoreSoftDeleted(saved.capture());
        assertThat(saved.getValue().getDelFlag()).isZero();
        assertThat(saved.getValue().getTenantId()).isEqualTo(1L);
        assertThat(saved.getValue().getModelName()).isEqualTo("费用报销");
        assertThat(saved.getValue().getBpmnXml()).isEqualTo("<definitions/>");
        verify(mapper, never()).updateById(any(FlowModel.class));
    }

    @Test
    void restoreDoesNotReportSuccessWhenNoDeletedRowIsUpdated() {
        FlowModelMapper mapper = mock(FlowModelMapper.class);
        when(mapper.selectByModelKeyAndTenantIdIncludingDeleted("market_expense_approval", 1L))
                .thenReturn(deletedModel());
        when(mapper.restoreSoftDeleted(any(FlowModel.class))).thenReturn(0);

        FlowModel incoming = new FlowModel();
        incoming.setModelKey("market_expense_approval");
        incoming.setModelName("费用报销");

        assertThatThrownBy(() -> restore(mapper, incoming))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("恢复软删流程模型失败");
        verify(mapper, never()).updateById(any(FlowModel.class));
    }

    @Test
    void activeModelIsNotOverwrittenByRestore() {
        FlowModelMapper mapper = mock(FlowModelMapper.class);
        FlowModel active = deletedModel();
        active.setDelFlag(0);
        when(mapper.selectByModelKeyAndTenantIdIncludingDeleted("market_expense_approval", 1L))
                .thenReturn(active);
        when(mapper.countByModelKeyAndTenantId("market_expense_approval", 1L, null)).thenReturn(1L);

        FlowModel incoming = new FlowModel();
        incoming.setModelKey("market_expense_approval");
        incoming.setModelName("费用报销");

        assertThatThrownBy(() -> restore(mapper, incoming))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("模型Key已存在");
        verify(mapper, never()).restoreSoftDeleted(any());
        verify(mapper, never()).updateById(any(FlowModel.class));
    }

    private static FlowModel restore(FlowModelMapper mapper, FlowModel incoming) {
        Harness service = new Harness(mapper);
        LoginUser user = new LoginUser();
        user.setUserId(9L);
        user.setTenantId(1L);
        user.setUsername("importer");
        try (LoginUserContextHolder.Scope ignored = LoginUserContextHolder.open(user)) {
            return service.restoreOrCreateModel(incoming);
        }
    }

    private static FlowModel deletedModel() {
        FlowModel deleted = new FlowModel();
        deleted.setId("model-1");
        deleted.setTenantId(1L);
        deleted.setModelKey("market_expense_approval");
        deleted.setModelName("旧名称");
        deleted.setDelFlag(1);
        deleted.setBpmnXml("<old/>");
        return deleted;
    }

    private static final class Harness extends FlowModelServiceImpl {
        private Harness(FlowModelMapper mapper) {
            this.baseMapper = mapper;
        }
    }
}
