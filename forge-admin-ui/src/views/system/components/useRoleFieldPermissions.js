import { useDialog, useMessage } from 'naive-ui'
import { computed, onMounted, ref, watch } from 'vue'
import {
  getFieldPermissionDetail,
  listFieldPermissionRoles,
  listFieldPermissionTargets,
  saveRoleFieldAccess,
} from '@/api/system/fieldPermission'
import { INHERIT_LEVEL, normalizeFieldAccess } from './role-field-access-options'

function unwrap(response) {
  return response?.data ?? response
}

function legacyLabel(policy, grant) {
  if (!policy || policy.mode === 'OPEN')
    return '页面原有权限'
  if (Number(grant?.canEdit) === 1)
    return '可查看、可编辑'
  if (Number(grant?.canView) === 1)
    return '仅查看'
  return policy.unauthorizedAction === 'MASK' ? '脱敏' : '隐藏'
}

function readRoleFields(detail, roleId) {
  const fields = new Map((detail?.target?.fields || []).map(field => [field.code, field]))
  const policies = new Map((detail?.policies || []).map(policy => [policy.fieldCode, policy]))
  const grants = new Map()
  for (const grant of detail?.roleGrants || []) {
    if (String(grant.roleId) !== roleId)
      continue
    grants.set(grant.fieldCode, grant)
    if (grant.accessLevel && !fields.has(grant.fieldCode)) {
      fields.set(grant.fieldCode, {
        code: grant.fieldCode,
        label: policies.get(grant.fieldCode)?.fieldLabel || grant.fieldCode,
        unavailable: true,
      })
    }
  }
  return [...fields.values()].map((field) => {
    const grant = grants.get(field.code)
    return {
      ...field,
      access: normalizeFieldAccess(grant?.accessLevel || INHERIT_LEVEL, grant?.maskRule, grant?.maskPattern),
      inherited: legacyLabel(policies.get(field.code), grant),
    }
  })
}

function sameAccess(left, right) {
  return left.level === right.level && left.maskRule === right.maskRule && left.maskPattern === right.maskPattern
}

export function useRoleFieldPermissions(context = null) {
  const dialog = useDialog()
  const message = useMessage()
  const roles = ref([])
  const pages = ref([])
  const catalogLoading = ref(false)
  const catalogErrors = ref([])
  const roleSelection = ref(null)
  const pageSelection = ref(null)
  const selectedRoleId = computed(() => context ? String(context.value.role.id) : roleSelection.value)
  const pageCode = computed(() => context ? context.value.target.objectCode : pageSelection.value)
  const selectedRole = computed(() => context ? { ...context.value.role, id: selectedRoleId.value } : roles.value.find(role => role.id === selectedRoleId.value))
  const selectedPage = computed(() => context ? { value: pageCode.value } : pages.value.find(page => page.value === pageCode.value))
  const roleQuery = ref('')
  const fieldQuery = ref('')
  const configuredOnly = ref(false)
  const fields = ref([])
  const changes = ref(new Map())
  const lastSavedAt = ref(null)
  const fieldsLoading = ref(false)
  const fieldsError = ref('')
  const saving = ref(false)
  const canEdit = ref(false)
  let loadSequence = 0

  const filteredRoles = computed(() => {
    const query = roleQuery.value.trim().toLowerCase()
    return roles.value.filter(role => `${role.roleName} ${role.roleKey || ''}`.toLowerCase().includes(query))
  })
  const fieldAccess = field => changes.value.get(field.code) ?? field.access
  const configuredCount = computed(() => fields.value.filter(field => fieldAccess(field).level !== INHERIT_LEVEL).length)
  const filteredFields = computed(() => {
    const query = fieldQuery.value.trim().toLowerCase()
    return fields.value.filter(field => (!configuredOnly.value || fieldAccess(field).level !== INHERIT_LEVEL)
      && `${field.label} ${field.code}`.toLowerCase().includes(query))
  })
  const pageOptions = computed(() => ['code', 'lowcode'].map(source => ({
    type: 'group',
    key: source,
    label: source === 'code' ? '系统页面' : '低代码页面',
    children: pages.value.filter(page => page.source === source),
  })).filter(group => group.children.length))

  async function loadCatalog() {
    catalogLoading.value = true
    catalogErrors.value = []
    const [roleResult, pageResult] = await Promise.allSettled([
      listFieldPermissionRoles({ needTip: false }),
      listFieldPermissionTargets({ needTip: false }),
    ])
    if (roleResult.status === 'fulfilled') {
      roles.value = (unwrap(roleResult.value) || []).map(role => ({ ...role, id: String(role.id) }))
    }
    else {
      catalogErrors.value.push('角色列表')
    }
    if (pageResult.status === 'fulfilled') {
      pages.value = (unwrap(pageResult.value) || []).map(target => ({
        value: target.objectCode,
        label: target.label,
        source: target.source === 'LOWCODE' ? 'lowcode' : 'code',
      }))
    }
    else {
      catalogErrors.value.push('页面列表')
    }
    catalogLoading.value = false
  }

  async function loadFields() {
    const sequence = ++loadSequence
    const role = selectedRole.value
    const page = selectedPage.value
    fields.value = []
    fieldsError.value = ''
    canEdit.value = false
    fieldsLoading.value = Boolean(role && page)
    if (!role || !page)
      return
    try {
      const detail = unwrap(await getFieldPermissionDetail(page.value))
      if (sequence === loadSequence) {
        canEdit.value = detail?.canEdit === true
        fields.value = readRoleFields(detail, role.id)
      }
    }
    catch (error) {
      if (sequence === loadSequence)
        fieldsError.value = error?.message || '字段权限加载失败'
    }
    finally {
      if (sequence === loadSequence)
        fieldsLoading.value = false
    }
  }

  function setAccess(targets, level, maskRule, maskPattern) {
    if (!canEdit.value || saving.value)
      return
    const updated = new Map(changes.value)
    const access = normalizeFieldAccess(level, maskRule, maskPattern)
    for (const field of targets) {
      if (sameAccess(field.access, access))
        updated.delete(field.code)
      else
        updated.set(field.code, access)
    }
    changes.value = updated
  }

  function discardChanges() {
    changes.value = new Map()
  }

  function changeSelection(selection, value) {
    if (saving.value || selection.value === value)
      return
    function apply() {
      discardChanges()
      lastSavedAt.value = null
      fieldQuery.value = ''
      configuredOnly.value = false
      selection.value = value
    }
    if (!changes.value.size) {
      apply()
      return
    }
    dialog.warning({
      title: '放弃未保存的修改？',
      content: '切换后将清除当前角色和页面上的未保存修改。',
      positiveText: '放弃并切换',
      negativeText: '继续编辑',
      onPositiveClick: apply,
    })
  }

  async function save({ quiet = false } = {}) {
    if (!changes.value.size)
      return true
    if (!canEdit.value || saving.value || fieldsLoading.value || !selectedRole.value || !selectedPage.value)
      return false
    saving.value = true
    try {
      const result = await saveRoleFieldAccess({
        objectCode: pageCode.value,
        roleId: selectedRoleId.value,
        changes: [...changes.value].map(([fieldCode, access]) => ({ fieldCode, ...access })),
      })
      if (result?.code !== 200)
        throw new Error(result?.message || '保存字段权限失败')
      discardChanges()
      lastSavedAt.value = new Date()
      if (!quiet)
        message.success('角色字段权限已保存')
      await loadFields()
      return true
    }
    catch (error) {
      if (quiet)
        throw error
      message.error(error?.message || '保存字段权限失败')
      return false
    }
    finally {
      saving.value = false
    }
  }

  watch([selectedRoleId, pageCode], loadFields, { immediate: !!context })
  if (!context)
    onMounted(loadCatalog)

  return {
    canEdit,
    catalogLoading,
    catalogErrors,
    configuredCount,
    configuredOnly,
    changes,
    discardChanges,
    fields,
    fieldAccess,
    fieldsLoading,
    fieldsError,
    fieldQuery,
    filteredFields,
    filteredRoles,
    loadCatalog,
    loadFields,
    lastSavedAt,
    pageCode,
    pageOptions,
    roleQuery,
    save,
    saving,
    selectedPage,
    selectedRole,
    selectedRoleId,
    setAccess,
    selectRole: id => changeSelection(roleSelection, id),
    selectPage: code => changeSelection(pageSelection, code),
  }
}
