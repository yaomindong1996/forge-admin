import { useDictStore } from '@/stores/system/dictStore'
import { createAutoCodeSync } from '@/utils/code-from-label'
import { resolveManageableDataScopeOptions, ROLE_DATA_SCOPE, roleDataScopeLabel, roleDataScopeOptionLabel } from '../role-data-scope'
import { buildSystemEditCards } from './systemEditLayout'

export const ROLE_DATA_SCOPE_DICT = 'sys_role_data_scope'
export const ROLE_TYPE_DICT = 'sys_role_type'
export const ROLE_NORMAL_DISABLE_DICT = 'sys_normal_disable'
export const ROLE_YES_NO_DICT = 'sys_yes_no'
/** 未选分组时的落库默认：业务角色 */
export const ROLE_TYPE_BUSINESS = 2
export const SYSTEM_ROLE_EDIT_DICT_TYPES = [
  ROLE_TYPE_DICT,
  ROLE_DATA_SCOPE_DICT,
  ROLE_NORMAL_DISABLE_DICT,
  ROLE_YES_NO_DICT,
]
export const SYSTEM_ROLE_CREATE_DEFAULTS = Object.freeze({
  roleType: ROLE_TYPE_BUSINESS,
  dataScope: ROLE_DATA_SCOPE.SELF,
  sort: 0,
  roleStatus: 1,
  isSystem: 0,
})

export function toNumberOptions(options = []) {
  return options.map(item => ({
    ...item,
    value: Number(item.value),
  }))
}

export function getDictNumberOptionsFromCache(dictType) {
  try {
    const cached = useDictStore().dictCache.get(dictType) || []
    return toNumberOptions(cached)
  }
  catch {
    return []
  }
}

export function createRoleKeyAutoCode() {
  return createAutoCodeSync({
    scene: 'roleKey',
    targetField: 'roleKey',
  })
}

/** 角色新增、编辑与快捷新增共用表单。字典项快捷维护仅在正式页开启。 */
export function buildSystemRoleEditSchema({
  roleKeyAutoCode,
  roleTypeOptions,
  manageableDataScopeOptions,
  dataScopeLabels = manageableDataScopeOptions,
  roleStatusOptions,
  yesNoOptions,
  withFieldQuickCreate = false,
  canEditBuiltInProtection = false,
} = {}) {
  const dictQc = (dictType, linkLabel) => (withFieldQuickCreate
    ? { quickCreate: { preset: 'dictData', dictType, linkLabel } }
    : {})
  const builtInProtectionEditable = canEditBuiltInProtection === true

  return buildSystemEditCards([
    {
      label: '基础信息',
      icon: 'forge:module',
      fields: [
        {
          field: 'roleName',
          label: '角色名称',
          type: 'input',
          rules: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
          props: { placeholder: '请输入角色名称' },
          onChange: roleKeyAutoCode.onSourceChange,
        },
        {
          field: 'roleKey',
          label: '权限字符',
          type: 'input',
          rules: [{ required: true, message: '请输入权限字符', trigger: 'blur' }],
          labelTip: '根据角色名称自动生成全拼，可手动修改',
          props: { placeholder: '自动生成，如：xi_tong_guan_li_yuan' },
          onChange: roleKeyAutoCode.onTargetChange,
        },
        {
          field: 'dataScope',
          label: '默认数据范围',
          type: 'select',
          defaultValue: SYSTEM_ROLE_CREATE_DEFAULTS.dataScope,
          clearable: false,
          labelTip: '页面覆盖优先于此范围。可在角色授权中配置自定义组织。',
          description: '租户管理员可用本租户数据，普通用户请选择组织、区划或个人范围。',
          rules: [{ required: true, type: 'number', message: '请选择数据范围', trigger: 'change' }],
          props: {
            placeholder: '请选择数据范围',
            options: manageableDataScopeOptions?.filter(option => Number(option.value) !== ROLE_DATA_SCOPE.CUSTOM).map(option => ({
              ...option,
              label: roleDataScopeOptionLabel(option.label, option.value),
            })),
            fallbackOption: value => ({ value, label: roleDataScopeLabel(value, dataScopeLabels), disabled: true }),
          },
        },
        {
          field: 'sort',
          label: '排序',
          type: 'number',
          defaultValue: SYSTEM_ROLE_CREATE_DEFAULTS.sort,
          props: { placeholder: '排序值', min: 0 },
        },
      ],
    },
    {
      label: '状态配置',
      icon: 'forge:actions',
      fields: [
        {
          field: 'roleStatus',
          label: '角色状态',
          type: 'radio',
          defaultValue: SYSTEM_ROLE_CREATE_DEFAULTS.roleStatus,
          props: { options: roleStatusOptions },
        },
        {
          field: 'isSystem',
          label: '内置保护',
          type: 'radio',
          readonly: !builtInProtectionEditable,
          defaultValue: SYSTEM_ROLE_CREATE_DEFAULTS.isSystem,
          labelTip: builtInProtectionEditable
            ? '开启后不可删除、不可停用、不可改权限字符；租户管理员不可维护。仅超级管理员可开关。'
            : '仅超级管理员可开关。内置角色不可删除、不可停用、不可改权限字符。',
          props: {
            disabled: !builtInProtectionEditable,
            options: yesNoOptions,
          },
        },
        {
          field: 'roleType',
          label: '分组标签',
          type: 'select',
          labelTip: '仅用于列表分组与筛选，不决定菜单/数据权限；权限在角色授权中配置。',
          defaultValue: SYSTEM_ROLE_CREATE_DEFAULTS.roleType,
          clearable: true,
          ...dictQc(ROLE_TYPE_DICT, '新增分组'),
          props: {
            placeholder: '可选，默认业务角色',
            clearable: true,
            options: roleTypeOptions,
          },
        },
        {
          field: 'remark',
          label: '备注',
          type: 'textarea',
          props: { placeholder: '请输入备注', rows: 3 },
        },
      ],
    },
  ])
}

export function resolveRoleEditSchemaOptions(userStore, dictValue, targetUserType) {
  const cached = {
    roleTypeOptions: getDictNumberOptionsFromCache(ROLE_TYPE_DICT),
    dataScopeOptions: getDictNumberOptionsFromCache(ROLE_DATA_SCOPE_DICT),
    roleStatusOptions: getDictNumberOptionsFromCache(ROLE_NORMAL_DISABLE_DICT),
    yesNoOptions: getDictNumberOptionsFromCache(ROLE_YES_NO_DICT),
  }
  const buildResult = (roleTypeOptions, dataScopeOptions, roleStatusOptions, yesNoOptions) => ({
    roleTypeOptions,
    manageableDataScopeOptions: resolveManageableDataScopeOptions(dataScopeOptions, userStore, targetUserType),
    dataScopeLabels: dataScopeOptions,
    roleStatusOptions,
    yesNoOptions,
  })

  if (!dictValue)
    return buildResult(cached.roleTypeOptions, cached.dataScopeOptions, cached.roleStatusOptions, cached.yesNoOptions)

  const roleTypeOptions = toNumberOptions(dictValue[ROLE_TYPE_DICT] || [])
  const dataScopeOptions = toNumberOptions(dictValue[ROLE_DATA_SCOPE_DICT] || [])
  const roleStatusOptions = toNumberOptions(dictValue[ROLE_NORMAL_DISABLE_DICT] || [])
  const yesNoOptions = toNumberOptions(dictValue[ROLE_YES_NO_DICT] || [])

  return buildResult(
    roleTypeOptions.length ? roleTypeOptions : cached.roleTypeOptions,
    dataScopeOptions.length ? dataScopeOptions : cached.dataScopeOptions,
    roleStatusOptions.length ? roleStatusOptions : cached.roleStatusOptions,
    yesNoOptions.length ? yesNoOptions : cached.yesNoOptions,
  )
}
