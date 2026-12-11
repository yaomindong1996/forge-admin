import { canBindRoleDataScope, roleAssignmentUserType, roleDataScopeBindingHint } from '@/views/system/role-data-scope'
import { SYSTEM_EDIT_FORM_LAYOUT } from '@/views/system/schemas/systemEditLayout'
import {
  buildSystemRoleEditSchema,
  createRoleKeyAutoCode,
  resolveRoleEditSchemaOptions,
  SYSTEM_ROLE_CREATE_DEFAULTS,
  SYSTEM_ROLE_EDIT_DICT_TYPES,
} from '@/views/system/schemas/systemRoleEditSchema'
import { resolveCreatedRoleRecord } from '../resolveCreatedRecord'
import { resolveDefaultsFromForm } from '../resolveDefaults'
import { submitQuickCreateApi } from '../submitApi'

const ROLE_ORG_SCOPE_GLOBAL = 1

const roleKeyAutoCode = createRoleKeyAutoCode()

function targetUserType({ config, userStore, parentFormData }) {
  return config?.forUserAssignment ? roleAssignmentUserType(userStore, parentFormData) : undefined
}

function applyRoleQuickCreateBeforeSubmit(formData, ctx) {
  const { userStore } = ctx
  const next = { ...formData }
  if (!next.orgScopeType)
    next.orgScopeType = ROLE_ORG_SCOPE_GLOBAL
  next.tenantId = userStore?.userInfo?.tenantId ?? userStore?.tenantId
  return next
}

export function createSystemRoleQuickCreatePreset() {
  return {
    key: 'systemRole',
    permission: 'system:role:add',
    linkLabel: '新增角色',
    modalTitle: '新增角色',
    submitApi: 'post@/system/role/add',
    valueField: 'id',
    labelField: 'roleName',
    formLayout: { ...SYSTEM_EDIT_FORM_LAYOUT },
    editSchemaDictTypes: SYSTEM_ROLE_EDIT_DICT_TYPES,
    buildSchema(ctx = {}) {
      const options = resolveRoleEditSchemaOptions(ctx.userStore, ctx.dict, targetUserType(ctx))
      return buildSystemRoleEditSchema({
        roleKeyAutoCode,
        ...options,
        canEditBuiltInProtection: ctx.userStore?.isAdmin === true,
      })
    },
    buildInitialValues(ctx = {}) {
      roleKeyAutoCode.reset()
      const { userStore, parentFormData, config } = ctx
      const fromForm = resolveDefaultsFromForm(config?.defaultsFromForm, parentFormData)
      return {
        ...SYSTEM_ROLE_CREATE_DEFAULTS,
        orgScopeType: ROLE_ORG_SCOPE_GLOBAL,
        tenantId: userStore?.userInfo?.tenantId ?? userStore?.tenantId,
        ...fromForm,
      }
    },
    beforeOpen() {
      return { ok: true }
    },
    async submit(payload, ctx) {
      const body = applyRoleQuickCreateBeforeSubmit({ ...payload }, ctx)
      const userType = targetUserType(ctx)
      if (userType != null && !canBindRoleDataScope(body.dataScope, userType)) {
        throw new Error(`该数据范围${roleDataScopeBindingHint(body.dataScope)}，请调整数据范围`)
      }
      await submitQuickCreateApi('post@/system/role/add', body)
      const record = await resolveCreatedRoleRecord(body, body.tenantId)
      return { submitted: body, record }
    },
  }
}
