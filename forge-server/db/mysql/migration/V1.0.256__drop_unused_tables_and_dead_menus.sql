-- 删除无运行时代码引用的废弃表，并下线未开发页面的空挂菜单。
-- 图片生成仍由智能体对话使用，ai:image:generate / ai:image:page 改挂到智能体菜单后保留。
-- sys_resource 使用主键墓碑逻辑删除；sys_role_resource 按既有约定物理清理。
-- sys_resource_0607 仍被历史迁移 V1.0.166 更新，空库回放需要该表存在，故在本版本删除。

-- 1) 保留图片权限：补按钮并改挂到仍存在的智能体菜单
INSERT INTO sys_resource (
    tenant_id, resource_name, parent_id, resource_type, sort, is_public,
    menu_status, visible, perms, client_code, min_user_type, del_flag, remark
)
SELECT 1, '生成图片', agent.id, 3, 90, 0,
       1, 1, 'ai:image:generate', 'pc', 2, 0, '智能体对话图片生成'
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

UPDATE sys_resource image_btn
INNER JOIN sys_resource agent
        ON agent.tenant_id = 1
       AND agent.del_flag = 0
       AND agent.path = '/ai/agent'
       AND agent.resource_type = 2
SET image_btn.parent_id = agent.id,
    image_btn.update_by = 1,
    image_btn.update_time = NOW()
WHERE image_btn.tenant_id = 1
  AND image_btn.del_flag = 0
  AND image_btn.resource_type = 3
  AND image_btn.perms IN ('ai:image:generate', 'ai:image:page');

INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
SELECT DISTINCT old_grant.tenant_id, old_grant.role_id, image_btn.id, NOW()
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

-- 2) 清理空挂菜单及其按钮的角色授权
DELETE FROM sys_role_resource
WHERE resource_id IN (
    SELECT id FROM (
        SELECT dead.id
        FROM sys_resource dead
        WHERE dead.del_flag = 0
          AND (
              dead.path IN (
                  '/test/template',
                  '/app',
                  '/cac',
                  '/pages/test',
                  '/ai/ai-tools',
                  '/ai/ai-tools/image-generate',
                  '/ai/ai-tools/voice',
                  '/ai/agent-create',
                  '/ai/agent-workspace/ai-create'
              )
              OR dead.perms IN (
                  'ai:voice:config',
                  'ai:voice:asr',
                  'ai:voice:tts',
                  'ai:agent:ai-create',
                  'ai:agent:ai-create:confirm'
              )
              OR dead.parent_id IN (
                  SELECT id FROM (
                      SELECT id
                      FROM sys_resource
                      WHERE del_flag = 0
                        AND path IN (
                            '/test/template',
                            '/app',
                            '/cac',
                            '/pages/test',
                            '/ai/ai-tools',
                            '/ai/ai-tools/image-generate',
                            '/ai/ai-tools/voice',
                            '/ai/agent-create',
                            '/ai/agent-workspace/ai-create'
                        )
                  ) dead_parent
              )
          )
          AND NOT (
              dead.resource_type = 3
              AND dead.perms IN ('ai:image:generate', 'ai:image:page')
          )
    ) retired
);

-- 3) 逻辑删除空挂菜单
UPDATE sys_resource dead
SET dead.del_flag = dead.id,
    dead.update_by = 1,
    dead.update_time = NOW()
WHERE dead.del_flag = 0
  AND (
      dead.path IN (
          '/test/template',
          '/app',
          '/cac',
          '/pages/test',
          '/ai/ai-tools',
          '/ai/ai-tools/image-generate',
          '/ai/ai-tools/voice',
          '/ai/agent-create',
          '/ai/agent-workspace/ai-create'
      )
      OR dead.perms IN (
          'ai:voice:config',
          'ai:voice:asr',
          'ai:voice:tts',
          'ai:agent:ai-create',
          'ai:agent:ai-create:confirm'
      )
      OR dead.parent_id IN (
          SELECT id FROM (
              SELECT id
              FROM sys_resource
              WHERE path IN (
                  '/test/template',
                  '/app',
                  '/cac',
                  '/pages/test',
                  '/ai/ai-tools',
                  '/ai/ai-tools/image-generate',
                  '/ai/ai-tools/voice',
                  '/ai/agent-create',
                  '/ai/agent-workspace/ai-create'
              )
          ) dead_parent
      )
  )
  AND NOT (
      dead.resource_type = 3
      AND dead.perms IN ('ai:image:generate', 'ai:image:page')
  );

-- 4) 删除废弃表
DROP TABLE IF EXISTS
    `ai_business_event_outbox`,
    `ai_business_event_sequence`,
    `ai_business_flow_callback_inbox`,
    `ai_business_flow_remote_command`,
    `sys_flow_notify_outbox`,
    `sys_flow_projection_outbox`,
    `sys_flow_statistics`,
    `sys_auth_online_user_history`,
    `sys_social_todo_link`,
    `sys_resource_0607`,
    `ai_agent_generate_record`,
    `ai_lowcode_publish_task`;
