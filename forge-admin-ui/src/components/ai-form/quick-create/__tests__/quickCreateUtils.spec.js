import { describe, expect, it } from 'vitest'
import { buildSystemRoleEditSchema, createRoleKeyAutoCode } from '@/views/system/schemas/systemRoleEditSchema'
import { hasQuickCreatePermission } from '../permissions'
import {
  createDictDataQuickCreatePreset,
  isPlatformDictQuickCreateBlocked,
  isPlatformDictType,
} from '../presets/dictData'
import { resolveQuickCreateDefinition } from '../registry'
import { resolveDefaultsFromForm, resolveUserFormOrgId } from '../resolveDefaults'
import { mergeQuickCreateSelection } from '../selectionBackfill'

describe('quickCreate permissions', () => {
  it('未命中权限时不展示入口', () => {
    const store = { isAdmin: false, permissions: ['system:user:list'], apiPermissions: [] }
    expect(hasQuickCreatePermission(store, 'system:role:add')).toBe(false)
    expect(hasQuickCreatePermission(store, 'system:dict:add')).toBe(false)
  })

  it('apiPermissions URL 不能冒充业务 add 权限码', () => {
    const store = {
      isAdmin: false,
      permissions: [],
      apiPermissions: ['/**', 'POST /system/dict/data/add'],
    }
    expect(hasQuickCreatePermission(store, 'system:dict:add')).toBe(false)
  })

  it('支持通配符与 admin', () => {
    expect(hasQuickCreatePermission({ isAdmin: true, permissions: [] }, 'system:role:add')).toBe(true)
    expect(hasQuickCreatePermission({ isAdmin: true, permissions: [] }, 'system:dict:add')).toBe(true)
    expect(hasQuickCreatePermission({ permissions: ['system:role:*'] }, 'system:role:add')).toBe(true)
    expect(hasQuickCreatePermission({ permissions: ['system:dict:add'] }, 'system:dict:add')).toBe(true)
    expect(hasQuickCreatePermission({ permissions: ['system:dict:edit'] }, [
      'system:dict:add',
      'system:dict:edit',
      'system:dict:remove',
    ])).toBe(true)
    expect(hasQuickCreatePermission({ permissions: ['system:user:add'] }, [
      'system:dict:add',
      'system:dict:edit',
    ])).toBe(false)
    expect(hasQuickCreatePermission({ permissions: ['*:*:*'] }, 'system:post:add')).toBe(true)
  })
})

describe('quickCreate defaults', () => {
  it('解析 $form 引用', () => {
    expect(resolveDefaultsFromForm({ orgId: '$form.mainOrgId' }, { mainOrgId: 9 })).toEqual({ orgId: 9 })
  })

  it('组织预填 mainOrgId 优先', () => {
    expect(resolveUserFormOrgId({ mainOrgId: 3, orgIds: [8, 9] })).toBe(3)
    expect(resolveUserFormOrgId({ orgIds: [8, 9] })).toBe(8)
    expect(resolveUserFormOrgId({})).toBe(null)
  })
})

describe('quickCreate selection backfill', () => {
  it('多选 merge 去重', () => {
    expect(mergeQuickCreateSelection('1,2', 3, true)).toBe('1,2,3')
    expect(mergeQuickCreateSelection('1,2', 2, true)).toBe('1,2')
  })
})

describe('quickCreate registry', () => {
  it('解析 systemRole 预设', () => {
    const def = resolveQuickCreateDefinition({ quickCreate: { preset: 'systemRole' } })
    expect(def?.permission).toBe('system:role:add')
    expect(def?.linkLabel).toBe('新增角色')
    const fields = def?.buildSchema?.({ userStore: { isAdmin: true } }).flatMap(card => card.children) || []
    expect(fields.some(item => item.field === 'isSystem')).toBe(true)
    expect(fields.some(item => item.field === 'roleName')).toBe(true)
    expect(def?.formLayout?.labelPlacement).toBe('top')
  })

  it('为用户快捷新增角色时按目标用户类型限制范围并预填可用值', async () => {
    const def = resolveQuickCreateDefinition({ quickCreate: { preset: 'systemRole', forUserAssignment: true } })
    const ctx = {
      config: def,
      userStore: { isAdmin: true, tenantId: 9 },
      dict: {
        sys_role_data_scope: [
          { label: '全部数据', value: '1' },
          { label: '本租户数据', value: '2' },
          { label: '本组织数据', value: '3' },
          { label: '个人数据', value: '5' },
          { label: '旧租户范围', value: '6' },
        ],
      },
    }
    const getScope = values => def.buildSchema(values).flatMap(card => card.children).find(field => field.field === 'dataScope')
    const tenantAdmin = { ...ctx, parentFormData: { userType: 1 } }
    const normalUser = { ...ctx, parentFormData: { userType: 2 } }
    expect(getScope(tenantAdmin).props.options.map(option => option.value)).toEqual([2, 3, 5])
    expect(getScope(normalUser).props.options.map(option => option.value)).toEqual([3, 5])
    expect(def.buildInitialValues(tenantAdmin).dataScope).toBe(5)
    expect(def.buildInitialValues(normalUser).dataScope).toBe(5)
    expect(getScope({ ...ctx, config: {} }).props.options[0].label).toBe('全部数据（仅系统管理员可绑定）')
    expect(getScope(tenantAdmin).props.fallbackOption(6)).toEqual({ value: 6, label: '本租户数据（历史配置）', disabled: true })
    await expect(def.submit({ dataScope: 1 }, tenantAdmin)).rejects.toThrow('仅系统管理员可绑定')
  })

  it('岗位快捷 schema 岗位类型含字典选项', () => {
    const def = resolveQuickCreateDefinition({ quickCreate: { preset: 'systemPost' } })
    const schema = def?.buildSchema?.({
      dict: {
        sys_post_type: [{ label: '管理', value: '1' }, { label: '业务', value: '2' }],
        sys_normal_disable: [{ label: '正常', value: '1' }],
      },
    }).flatMap(card => card.children) || []
    const postType = schema.find(item => item.field === 'postType')
    expect(postType?.type).toBe('radio')
    expect(postType?.props?.options?.length).toBeGreaterThan(0)
    expect(def?.editSchemaDictTypes).toContain('sys_post_type')
  })

  it('角色快捷 schema 与页面工厂字段一致', () => {
    const roleKeyAutoCode = createRoleKeyAutoCode()
    const schema = buildSystemRoleEditSchema({
      roleKeyAutoCode,
      roleTypeOptions: [{ label: '普通', value: 1 }],
      manageableDataScopeOptions: [{ label: '本部门', value: 2 }],
      roleStatusOptions: [{ label: '正常', value: 1 }],
      yesNoOptions: [{ label: '否', value: 0 }],
    })
    const fields = schema.flatMap(card => card.children)
    expect(fields.find(item => item.field === 'dataScope')?.description).toContain('租户管理员')
    expect(fields.find(item => item.field === 'dataScope')?.defaultValue).toBe(5)
    const isSystem = fields.find(item => item.field === 'isSystem')
    expect(isSystem?.label).toBe('内置保护')
    expect(isSystem?.readonly).toBe(true)
    expect(isSystem?.props?.disabled).toBe(true)
    const editable = buildSystemRoleEditSchema({
      roleKeyAutoCode,
      roleTypeOptions: [{ label: '普通', value: 1 }],
      manageableDataScopeOptions: [{ label: '本部门', value: 2 }],
      roleStatusOptions: [{ label: '正常', value: 1 }],
      yesNoOptions: [{ label: '否', value: 0 }],
      canEditBuiltInProtection: true,
    }).flatMap(card => card.children).find(item => item.field === 'isSystem')
    expect(editable?.readonly).toBe(false)
    expect(editable?.props?.disabled).toBe(false)
    const roleType = fields.find(item => item.field === 'roleType')
    expect(roleType?.label).toBe('分组标签')
    expect(roleType?.rules).toBeUndefined()
    expect(roleType?.defaultValue).toBe(2)
    expect(fields.find(item => item.field === 'roleStatus')?.type).toBe('radio')
  })

  it('角色正式页 withFieldQuickCreate 仅白名单字典字段有入口', () => {
    const roleKeyAutoCode = createRoleKeyAutoCode()
    const fields = buildSystemRoleEditSchema({
      roleKeyAutoCode,
      roleTypeOptions: [{ label: '普通', value: 1 }],
      manageableDataScopeOptions: [{ label: '本部门', value: 2 }],
      roleStatusOptions: [{ label: '正常', value: 1 }],
      yesNoOptions: [{ label: '否', value: 0 }],
      withFieldQuickCreate: true,
    }).flatMap(card => card.children)
    expect(fields.find(item => item.field === 'roleType')?.quickCreate).toEqual({
      preset: 'dictData',
      dictType: 'sys_role_type',
      linkLabel: '新增分组',
    })
    expect(fields.find(item => item.field === 'dataScope')?.quickCreate).toBeUndefined()
    expect(fields.find(item => item.field === 'roleStatus')?.quickCreate).toBeUndefined()
    expect(fields.find(item => item.field === 'isSystem')?.quickCreate).toBeUndefined()
    expect(resolveQuickCreateDefinition(fields.find(item => item.field === 'roleType'))?.permission)
      .toEqual(['system:dict:add', 'system:dict:edit', 'system:dict:remove'])
  })

  it('解析 dictData 预设并继承 dictType', () => {
    const def = resolveQuickCreateDefinition({
      dictType: 'crm_customer_level',
      quickCreate: { preset: 'dictData' },
    })
    expect(def?.preset).toBe('dictData')
    expect(def?.dictType).toBe('crm_customer_level')
    expect(def?.valueField).toBe('dictValue')
    expect(def?.manageMode).toBe(true)
    expect(def?.permission).toEqual(['system:dict:add', 'system:dict:edit', 'system:dict:remove'])
    expect(def?.linkLabel).toBe('管理字典项')
  })

  it('平台字典未入白名单时 resolve 为 null', () => {
    expect(resolveQuickCreateDefinition({
      quickCreate: { preset: 'dictData', dictType: 'sys_yes_no' },
    })).toBeNull()
    expect(resolveQuickCreateDefinition({
      quickCreate: { preset: 'dictData', dictType: 'sys_role_data_scope' },
    })).toBeNull()
  })

  it('字典快捷编辑不会用空值覆盖未加载的上级和关联字典', () => {
    const preset = createDictDataQuickCreatePreset()
    const ctx = { config: { dictType: 'biz_region' } }
    const partial = preset.buildEditInitialValues({
      dictCode: 9,
      label: '子项',
      value: 'child',
      dictSort: 2,
      status: 1,
      raw: {
        dictCode: 9,
        dictLabel: '子项',
        dictValue: 'child',
        dictSort: 2,
        dictStatus: 1,
      },
    }, ctx)

    expect(partial).not.toHaveProperty('parentDictCode')
    expect(partial).not.toHaveProperty('linkedDictType')
    expect(partial).not.toHaveProperty('linkedDictValue')

    const linked = preset.buildEditInitialValues({
      raw: {
        dictCode: 9,
        dictLabel: '子项',
        dictValue: 'child',
        dictSort: 2,
        dictStatus: 1,
        parentDictCode: 3,
        linkedDictType: 'biz_parent',
        linkedDictValue: 'p1',
      },
    }, ctx)
    expect(linked.parentDictCode).toBe(3)
    expect(linked.linkedDictType).toBe('biz_parent')
    expect(linked.linkedDictValue).toBe('p1')
  })

  it('平台 sys_ 字典标记与快捷新增白名单', () => {
    expect(isPlatformDictType('sys_user_type')).toBe(true)
    expect(isPlatformDictType('crm_customer_level')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_user_type')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_user_status')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_org_type')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_post_type')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_notice_type')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_role_type')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_req_method')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_user_sex')).toBe(false)
    expect(isPlatformDictQuickCreateBlocked('sys_enable_disable')).toBe(true)
    expect(isPlatformDictQuickCreateBlocked('sys_yes_no')).toBe(true)
    expect(isPlatformDictQuickCreateBlocked('sys_normal_disable')).toBe(true)
  })

  it('解析 systemOrg / systemClient 预设', () => {
    const org = resolveQuickCreateDefinition({ quickCreate: { preset: 'systemOrg' } })
    expect(org?.permission).toBe('system:org:add')
    expect(org?.linkLabel).toBe('新增组织')
    expect(org?.editSchemaDictTypes).toContain('sys_org_type')
    const orgSchema = org?.buildSchema?.({ dict: { sys_org_type: [{ label: '部门', value: '2' }], sys_normal_disable: [{ label: '正常', value: '1' }] } })
      .flatMap(card => card.children) || []
    expect(orgSchema.some(item => item.field === 'orgName')).toBe(true)
    expect(orgSchema.find(item => item.field === 'orgType')?.quickCreate).toBeUndefined()

    const client = resolveQuickCreateDefinition({ quickCreate: { preset: 'systemClient' } })
    expect(client?.permission).toBe('system:client:add')
    expect(client?.valueField).toBe('clientCode')
    const gate = client?.beforeOpen?.({ userStore: { isAdmin: false } })
    expect(gate?.ok).toBe(false)
  })
})
