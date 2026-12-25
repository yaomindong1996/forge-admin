-- 删除无运行时代码引用的废弃表，并下线未开发页面的空挂菜单。
-- 图片生成仍由智能体对话使用，ai:image:generate / ai:image:page 改挂到智能体菜单后保留。
-- sys_resource 使用主键墓碑逻辑删除；sys_role_resource 按既有约定物理清理。
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

INSERT INTO sys_resource (
    tenant_id, resource_name, parent_id, resource_type, sort, is_public,
    menu_status, visible, perms, client_code, min_user_type, del_flag, remark
)
SELECT 1, N'生成图片', agent.id, 3, 90, 0,
       1, 1, 'ai:image:generate', 'pc', 2, 0, N'智能体对话图片生成'
FROM (
    SELECT MIN(id) AS id
    FROM sys_resource
    WHERE tenant_id = 1 AND del_flag = 0 AND path = '/ai/agent' AND resource_type = 2
) agent
WHERE agent.id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM sys_resource existing
      WHERE existing.tenant_id = 1
        AND existing.del_flag = 0
        AND existing.resource_type = 3
        AND existing.perms = 'ai:image:generate'
  );
GO

UPDATE image_btn
SET parent_id = agent.id,
    update_by = 1,
    update_time = SYSUTCDATETIME()
FROM sys_resource image_btn
INNER JOIN sys_resource agent
        ON agent.tenant_id = 1
       AND agent.del_flag = 0
       AND agent.path = '/ai/agent'
       AND agent.resource_type = 2
WHERE image_btn.tenant_id = 1
  AND image_btn.del_flag = 0
  AND image_btn.resource_type = 3
  AND image_btn.perms IN ('ai:image:generate', 'ai:image:page');
GO

INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
SELECT DISTINCT old_grant.tenant_id, old_grant.role_id, image_btn.id, SYSUTCDATETIME()
FROM sys_role_resource old_grant
INNER JOIN sys_resource old_menu
        ON old_menu.id = old_grant.resource_id
       AND old_menu.del_flag = 0
       AND old_menu.path = '/ai/ai-tools/image-generate'
INNER JOIN sys_resource image_btn
        ON image_btn.tenant_id = old_grant.tenant_id
       AND image_btn.del_flag = 0
       AND image_btn.resource_type = 3
       AND image_btn.perms = 'ai:image:generate'
WHERE NOT EXISTS (
    SELECT 1
    FROM sys_role_resource existing
    WHERE existing.tenant_id = old_grant.tenant_id
      AND existing.role_id = old_grant.role_id
      AND existing.resource_id = image_btn.id
);
GO

DELETE rr
FROM sys_role_resource rr
INNER JOIN sys_resource dead ON dead.id = rr.resource_id
WHERE dead.del_flag = 0
  AND (
      dead.path IN (
          '/test/template', '/app', '/cac', '/pages/test',
          '/ai/ai-tools', '/ai/ai-tools/image-generate', '/ai/ai-tools/voice',
          '/ai/agent-create', '/ai/agent-workspace/ai-create'
      )
      OR dead.perms IN (
          'ai:voice:config', 'ai:voice:asr', 'ai:voice:tts',
          'ai:agent:ai-create', 'ai:agent:ai-create:confirm'
      )
      OR dead.parent_id IN (
          SELECT id
          FROM sys_resource
          WHERE del_flag = 0
            AND path IN (
                '/test/template', '/app', '/cac', '/pages/test',
                '/ai/ai-tools', '/ai/ai-tools/image-generate', '/ai/ai-tools/voice',
                '/ai/agent-create', '/ai/agent-workspace/ai-create'
            )
      )
  )
  AND NOT (
      dead.resource_type = 3
      AND dead.perms IN ('ai:image:generate', 'ai:image:page')
  );
GO

UPDATE dead
SET del_flag = dead.id,
    update_by = 1,
    update_time = SYSUTCDATETIME()
FROM sys_resource dead
WHERE dead.del_flag = 0
  AND (
      dead.path IN (
          '/test/template', '/app', '/cac', '/pages/test',
          '/ai/ai-tools', '/ai/ai-tools/image-generate', '/ai/ai-tools/voice',
          '/ai/agent-create', '/ai/agent-workspace/ai-create'
      )
      OR dead.perms IN (
          'ai:voice:config', 'ai:voice:asr', 'ai:voice:tts',
          'ai:agent:ai-create', 'ai:agent:ai-create:confirm'
      )
      OR dead.parent_id IN (
          SELECT id
          FROM sys_resource
          WHERE path IN (
              '/test/template', '/app', '/cac', '/pages/test',
              '/ai/ai-tools', '/ai/ai-tools/image-generate', '/ai/ai-tools/voice',
              '/ai/agent-create', '/ai/agent-workspace/ai-create'
          )
      )
  )
  AND NOT (
      dead.resource_type = 3
      AND dead.perms IN ('ai:image:generate', 'ai:image:page')
  );
GO

IF OBJECT_ID(N'ai_business_event_outbox', N'U') IS NOT NULL DROP TABLE ai_business_event_outbox;
IF OBJECT_ID(N'ai_business_event_sequence', N'U') IS NOT NULL DROP TABLE ai_business_event_sequence;
IF OBJECT_ID(N'ai_business_flow_callback_inbox', N'U') IS NOT NULL DROP TABLE ai_business_flow_callback_inbox;
IF OBJECT_ID(N'ai_business_flow_remote_command', N'U') IS NOT NULL DROP TABLE ai_business_flow_remote_command;
IF OBJECT_ID(N'sys_flow_notify_outbox', N'U') IS NOT NULL DROP TABLE sys_flow_notify_outbox;
IF OBJECT_ID(N'sys_flow_projection_outbox', N'U') IS NOT NULL DROP TABLE sys_flow_projection_outbox;
IF OBJECT_ID(N'sys_flow_statistics', N'U') IS NOT NULL DROP TABLE sys_flow_statistics;
IF OBJECT_ID(N'sys_auth_online_user_history', N'U') IS NOT NULL DROP TABLE sys_auth_online_user_history;
IF OBJECT_ID(N'sys_social_todo_link', N'U') IS NOT NULL DROP TABLE sys_social_todo_link;
IF OBJECT_ID(N'sys_resource_0607', N'U') IS NOT NULL DROP TABLE sys_resource_0607;
IF OBJECT_ID(N'ai_agent_generate_record', N'U') IS NOT NULL DROP TABLE ai_agent_generate_record;
IF OBJECT_ID(N'ai_lowcode_publish_task', N'U') IS NOT NULL DROP TABLE ai_lowcode_publish_task;
GO
