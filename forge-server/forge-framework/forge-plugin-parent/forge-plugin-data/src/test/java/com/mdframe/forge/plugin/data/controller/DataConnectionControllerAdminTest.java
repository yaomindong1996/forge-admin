package com.mdframe.forge.plugin.data.controller;

import com.mdframe.forge.plugin.data.service.DataConnectionService;
import com.mdframe.forge.plugin.data.support.DataConnectionSecurityValidator;
import com.mdframe.forge.plugin.data.support.DbDialectFactory;
import com.mdframe.forge.plugin.data.support.JdbcDataSourceProvider;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.SessionHelper;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class DataConnectionControllerAdminTest {

    @Test
    void testSavedRequiresAdmin() {
        DataConnectionService connectionService = mock(DataConnectionService.class);
        DataConnectionController controller = new DataConnectionController(
                connectionService,
                mock(JdbcDataSourceProvider.class),
                mock(DbDialectFactory.class),
                mock(DataConnectionSecurityValidator.class));

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(() -> SessionHelper.assertAdmin("仅超级管理员可以测试已保存的数据连接"))
                    .thenThrow(new BusinessException(403, "仅超级管理员可以测试已保存的数据连接"));

            assertThatThrownBy(() -> controller.testSaved(9L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("仅超级管理员可以测试已保存的数据连接");
            verify(connectionService, never()).getById(9L);
        }
    }
}
