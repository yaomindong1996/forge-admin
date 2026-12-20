import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick, reactive } from 'vue'
import { useUserManagementStore } from '@/stores/system/userManagementStore'

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn(), login: null }))
vi.mock('@/utils', () => ({ request: { get: mocks.get, post: mocks.post } }))
vi.mock('@/store', () => ({ useUserStore: () => mocks.login }))

let store
let pinia
let list
beforeEach(() => {
  vi.clearAllMocks()
  pinia = createPinia()
  setActivePinia(pinia)
  mocks.login = reactive({ userId: 9, isAdmin: false, activeOrgId: 10, userInfo: { tenantId: 1 } })
  mocks.get.mockResolvedValue({ code: 200, data: [] })
  mocks.post.mockResolvedValue({ code: 200 })
  window.$message = { success: vi.fn(), warning: vi.fn(), error: vi.fn() }
  window.$dialog = { warning: vi.fn() }
  list = { refresh: vi.fn(), clearSelection: vi.fn(), showEdit: vi.fn(), showDetail: vi.fn(), getSearchParams: () => ({}), getSelectedKeys: () => [] }
  store = useUserManagementStore()
  store.attachList(list)
})
afterEach(() => {
  store.$dispose()
  vi.restoreAllMocks()
})

function findSchemaField(schema, field) {
  for (const item of schema || []) {
    if (item?.field === field)
      return item
    const nested = findSchemaField(item?.children, field)
    if (nested)
      return nested
  }
  return undefined
}

describe('用户管理拆分行为契约', () => {
  it('组织选择、全部用户与筛选清除联动列表', () => {
    store.leftOrgTreeData = [{ id: 10, orgName: '测试组织' }]
    store.handleOrgNodeSelect([10])
    expect(store.beforeLoadList({ pageNum: 1 })).toEqual({ pageNum: 1, tenantId: 1, orgId: 10 })
    store.handleClearOrgFilter()
    expect(store.selectedOrgKeys).toEqual([])
    expect(store.beforeLoadList({})).toEqual({ tenantId: 1 })
    expect(list.refresh).toHaveBeenCalledTimes(2)
  })

  it('新增默认组织与编辑回显保持数字 ID 和客户端转换', () => {
    store.selectedOrgNode = { id: '20' }
    expect(store.beforeRenderUserForm({})).toMatchObject({ tenantId: 1, orgIds: [20], mainOrgId: 20, userType: 2 })
    expect(store.beforeRenderUserForm({ id: 8, orgIds: ['30'], mainOrgId: '30', allowedClients: 'web, app' }))
      .toMatchObject({ orgIds: [30], mainOrgId: 30, allowedClients: ['web', 'app'] })
  })

  it('提交强制登录租户，普通管理员不能提升用户类型', () => {
    const data = store.beforeSubmit({ userType: 0, tenantId: 99, orgIds: ['20', 20], roleIds: ['3'], allowedClients: ['web', 'app'] })
    expect(data).toMatchObject({ userType: 2, tenantId: 1, tenantIds: [1], orgIds: [20], mainOrgId: 20, roleIds: [3], allowedClients: 'web,app' })
    expect(store.beforeSubmit({ allowedClients: [] }).allowedClients).toBeNull()
  })

  it('根据目标用户类型禁用超范围角色，并允许移除已选的不兼容角色', () => {
    mocks.login.isAdmin = true
    const field = findSchemaField(store.editSchema, 'roleIds')
    const remoteOptions = [
      { label: '平台角色', value: 10, dataScope: 1 },
      { label: '租户管理员', value: 20, dataScope: 2 },
      { label: '部门成员', value: 30, dataScope: 3 },
    ]
    const roleOptions = formData => field.options({ remoteOptions, formData })
    expect(roleOptions({ userType: '0' })).toEqual(remoteOptions)
    expect(roleOptions({ userType: '1' }).map(option => Boolean(option.disabled))).toEqual([true, false, false])
    expect(roleOptions({ userType: '2' }).map(option => Boolean(option.disabled))).toEqual([true, true, false])
    const [selected] = roleOptions({ userType: 1, roleIds: '10,30' })
    expect(selected.disabled).toBe(false)
    expect(field.props.renderLabel(selected)).toContain('请移除，仅系统管理员可绑定')
    const legacyTenantRole = { value: 40, label: '历史租户角色', dataScope: 6 }
    const [legacyOption] = field.options({ remoteOptions: [legacyTenantRole], formData: { userType: 2 } })
    expect(legacyOption.disabled).toBe(true)
    expect(legacyOption.dataScopeHint).toContain('租户管理员')
    expect(field.quickCreate.forUserAssignment).toBe(true)
  })

  it('多选组织/角色/岗位的逗号串在提交时拆回 ID，避免被当成空列表', () => {
    const data = store.beforeSubmit({
      orgIds: '20,30',
      roleIds: '3,4',
      postIds: '7, 8',
      mainOrgId: null,
    })
    expect(data.orgIds).toEqual([20, 30])
    expect(data.roleIds).toEqual([3, 4])
    expect(data.postIds).toEqual([7, 8])
    expect(data.mainOrgId).toBe(20)

    const patch = {}
    findSchemaField(store.editSchema, 'orgIds').onChange({
      value: '20,30',
      context: { patchFormData: next => Object.assign(patch, next) },
    })
    expect(patch.mainOrgId).toBe(20)
  })

  it('字典异步更新后 Schema 响应式更新', () => {
    store.setDictionaries({ sys_user_status: [{ value: '1', label: '启用' }] })
    expect(store.searchSchema.find(item => item.field === 'userStatus').props.options).toEqual([{ value: 1, label: '启用' }])
    store.setDictionaries({ sys_user_status: [{ value: '0', label: '停用' }] })
    expect(store.userStatusOptions[0].value).toBe(0)
  })

  it('保留仍选中的主组织，切换主组织时清除上一组织的角色表单值', () => {
    const field = findSchemaField(store.editSchema, 'orgIds')
    const patchFormData = vi.fn()
    const formData = { id: 8, mainOrgId: 30, roleIds: [3] }
    field.onChange({ value: [20, 30], formData, context: { patchFormData } })
    expect(patchFormData).toHaveBeenLastCalledWith({ mainOrgId: 30 })
    field.onChange({ value: [20], formData, context: { patchFormData } })
    expect(patchFormData).toHaveBeenLastCalledWith({ mainOrgId: 20, roleIds: null })
  })

  it('非管理员用户隐藏自己的敏感操作，批量操作同样保护', async () => {
    const actions = store.tableColumns.find(column => column.prop === 'action').actions
    for (const key of ['resetPwd', 'relation', 'disable', 'enable', 'delete']) {
      expect(actions.find(action => action.key === key).visible({ id: '9', userStatus: 1 })).toBe(false)
    }
    expect(findSchemaField(store.editSchema, 'userStatus').vIf({ id: '9' })).toBe(false)
    store.handleUserSelectionChange({ keys: ['8', '9'] })
    await store.handleSubmitBatchAuth()
    expect(mocks.post).not.toHaveBeenCalled()
    expect(window.$message.warning).toHaveBeenCalledWith('批量操作不能包含当前登录用户')
  })

  it('系统管理员可维护自己：操作可见、状态可改、批量可包含自己', async () => {
    mocks.login.isAdmin = true
    const actions = store.tableColumns.find(column => column.prop === 'action').actions
    expect(actions.find(action => action.key === 'resetPwd').visible({ id: '9', userStatus: 1 })).toBe(true)
    expect(actions.find(action => action.key === 'relation').visible({ id: '9', userStatus: 1 })).toBe(true)
    expect(actions.find(action => action.key === 'disable').visible({ id: '9', userStatus: 1 })).toBe(true)
    expect(actions.find(action => action.key === 'enable').visible({ id: '9', userStatus: 0 })).toBe(true)
    expect(actions.find(action => action.key === 'delete').visible({ id: '9', userStatus: 1 })).toBe(true)
    expect(findSchemaField(store.editSchema, 'userStatus').vIf({ id: '9' })).toBe(true)
    // 系统管理员（userType=0）禁用/删除保护，不依赖硬编码 id
    expect(actions.find(action => action.key === 'disable').visible({ id: 1, userType: 0, userStatus: 1 })).toBe(false)
    expect(actions.find(action => action.key === 'delete').visible({ id: 1, userType: 0, userStatus: 1 })).toBe(false)
    expect(actions.find(action => action.key === 'disable').visible({ id: 99, userType: 0, userStatus: 1 })).toBe(false)
    expect(actions.find(action => action.key === 'delete').visible({ id: 99, userType: 0, userStatus: 1 })).toBe(false)
    expect(actions.find(action => action.key === 'disable').visible({ id: 9, userType: 2, userStatus: 1 })).toBe(true)
    // 批量授权允许包含自己
    store.batchAuthTenantId = 1
    store.batchAuthOrgId = 10
    store.checkedRoleKeys = [3]
    store.handleUserSelectionChange({ keys: ['9'] })
    mocks.get.mockResolvedValueOnce({ code: 200, data: [] })
    await store.handleSubmitBatchAuth()
    expect(mocks.post.mock.calls).toEqual([['/system/user/9/org-roles', { tenantId: 1, orgId: 10, roleIds: [3] }]])
  })

  it('角色排序、全选本页和清空选择保持跨页选择', () => {
    store.roleTableData = [{ id: 2 }, { id: 1 }, { id: 3 }]
    store.checkedRoleKeys = [1, 7]
    expect(store.orderedRoleTableData.map(role => role.id)).toEqual([1, 2, 3])
    store.handleCheckAll()
    expect(store.checkedRoleKeys).toEqual([1, 7, 2, 3])
    store.handleUncheckAll()
    expect(store.checkedRoleKeys).toEqual([])
  })

  it('角色查询保留租户、组织、分页和已授权用户优先参数', async () => {
    store.currentUser = { id: 8, tenantId: 2 }
    store.authOrgId = 10
    store.rolePagination = { page: 2, pageSize: 20, itemCount: 0 }
    mocks.get.mockResolvedValueOnce({ code: 200, data: { records: [{ id: 3 }], total: 21 } })
    await store.loadRoleList()
    expect(mocks.get).toHaveBeenCalledWith('/system/role/page', { params: { pageNum: 2, pageSize: 20, roleName: undefined, orgId: 10, prioritizedUserId: 8, tenantId: 2 } })
    expect(store.rolePagination.itemCount).toBe(21)
  })

  it('buildTenantParams 优先使用传入的操作租户，而不是管理员登录租户', () => {
    expect(store.buildTenantParams(99)).toEqual({ tenantId: 99 })
    expect(store.buildTenantParams()).toEqual({ tenantId: 1 })
    expect(store.buildTenantParams(null)).toEqual({ tenantId: 1 })
  })

  it('resolveOperationTenantId：显式操作租户 > 工作台成员租户 > 行上租户', () => {
    mocks.login.isAdmin = true
    mocks.login.userInfo = { tenantId: 4 }
    store.currentUser = { id: 76, tenantId: 1 }
    store.checkedTenantKeys = [1, 4]
    store.defaultTenantId = 1
    expect(store.resolveOperationTenantId()).toBe(4)

    store.relationOperationTenantId = 1
    expect(store.resolveOperationTenantId()).toBe(1)

    store.relationOperationTenantId = null
    mocks.login.userInfo = { tenantId: 1 }
    expect(store.resolveOperationTenantId()).toBe(1)
  })

  it('高级关系概览先加载租户成员并合并各租户组织绑定', async () => {
    mocks.login.isAdmin = true
    mocks.login.userInfo = { tenantId: 1 }
    store.tenantOptions = [
      { id: 1, tenantName: '默认租户' },
      { id: 4, tenantName: '小米连锁' },
    ]
    mocks.get
      .mockResolvedValueOnce({
        code: 200,
        data: [
          { tenantId: 1, isDefault: 1, status: 1 },
          { tenantId: 4, isDefault: 0, status: 1 },
        ],
      })
      .mockResolvedValueOnce({ code: 200, data: [] })
      .mockResolvedValueOnce({ code: 200, data: [{ orgId: 17, orgName: '小米连锁', isMain: 1 }] })
      .mockResolvedValueOnce({ code: 200, data: [] })
      .mockResolvedValueOnce({ code: 200, data: [] })

    await store.loadRelationOverview({ id: 76, tenantId: 1 })

    expect(mocks.get.mock.calls.map(call => call[0])).toEqual([
      '/system/user/76/tenants',
      '/system/user/76/org-bindings',
      '/system/user/76/org-bindings',
      '/system/post/list',
      '/system/user/76/posts',
    ])
    expect(mocks.get.mock.calls[1][1]).toEqual({ params: { tenantId: 1 } })
    expect(mocks.get.mock.calls[2][1]).toEqual({ params: { tenantId: 4 } })
    expect(store.currentUserOrgBindings).toEqual([{ orgId: 17, orgName: '小米连锁', isMain: 1 }])
    expect(store.relationOperationTenantId).toBe(1)
  })

  it('批量授权追加现有角色而非覆盖，成功清选择并刷新', async () => {
    store.selectedUserIds = [8, 7]
    store.batchAuthTenantId = 1
    store.batchAuthOrgId = 10
    store.checkedRoleKeys = [3, 4]
    mocks.get.mockResolvedValueOnce({ code: 200, data: ['2', '3'] }).mockResolvedValueOnce({ code: 200, data: [5] })
    await store.handleSubmitBatchAuth()
    expect(mocks.post.mock.calls).toEqual([
      ['/system/user/8/org-roles', { tenantId: 1, orgId: 10, roleIds: [2, 3, 4] }],
      ['/system/user/7/org-roles', { tenantId: 1, orgId: 10, roleIds: [5, 3, 4] }],
    ])
    expect(store.selectedUserIds).toEqual([])
    expect(list.clearSelection).toHaveBeenCalledOnce()
    expect(list.refresh).toHaveBeenCalledOnce()
    expect(store.batchAuthSubmitLoading).toBe(false)
  })

  it('单用户授权保留请求字段，失败不关闭且释放 loading', async () => {
    store.currentUser = { id: 8, tenantId: 2 }
    store.authOrgId = 10
    store.checkedRoleKeys = ['3']
    await nextTick()
    store.relationModalVisible = true
    vi.spyOn(console, 'error').mockImplementation(() => {})
    mocks.post.mockRejectedValueOnce(new Error('模拟失败'))
    await store.handleSubmitAuth()
    expect(mocks.post).toHaveBeenCalledWith('/system/user/8/org-roles', { orgId: 10, roleIds: [3], tenantId: 2 })
    expect(store.authSubmitLoading).toBe(false)
    expect(store.relationModalVisible).toBe(true)
    expect(list.refresh).not.toHaveBeenCalled()
  })

  it('主组织、主岗位和默认租户不保留已移除选项', async () => {
    store.mainOrgId = 10
    store.checkedOrgKeys = [20]
    store.mainPostId = 30
    store.checkedPostKeys = [40]
    store.defaultTenantId = 1
    store.checkedTenantKeys = [2]
    await nextTick()
    expect(store.mainOrgId).toBe(20)
    expect(store.mainPostId).toBeNull()
    expect(store.defaultTenantId).toBe(2)
  })

  it('组织为空时不提交，主组织有效后按既有协议保存', async () => {
    store.currentUser = { id: 8 }
    await store.handleSubmitOrg()
    expect(mocks.post).not.toHaveBeenCalled()
    store.handleOrgCheckedKeysChange(['10', '20'])
    await store.handleSubmitOrg()
    expect(mocks.post).toHaveBeenCalledWith('/system/user/8/orgs', { orgIds: [10, 20], mainOrgId: 10 }, { params: { tenantId: 1 } })
  })

  it('管理员租户页签与批量入口响应登录角色', async () => {
    expect(store.relationTabItems.map(item => item.key)).not.toContain('tenant')
    await store.handleOpenBatchTenant()
    expect(store.batchTenantModalVisible).toBe(false)
    mocks.login.isAdmin = true
    expect(store.relationTabItems.map(item => item.key)).toContain('tenant')
    expect(store.userBatchActionOptions.map(item => item.key)).toContain('tenant')
  })

  it('密码弹窗关闭立即清理密码，组件引用不进入 Pinia 状态', async () => {
    store.resetPwdModalVisible = true
    store.resetPwdForm = { id: 8, password: 'test-only' }
    store.resetPwdModalVisible = false
    await nextTick()
    expect(store.resetPwdForm).toEqual({ id: null, password: '' })
    expect(store.$state).not.toHaveProperty('crudRef')
    expect(store.$state).not.toHaveProperty('resetPwdFormRef')
  })

  it('卸载后重新进入创建新状态，旧请求不能污染新页面', async () => {
    let resolve
    mocks.get.mockReturnValueOnce(new Promise((done) => {
      resolve = done
    }))
    const oldStore = store
    const pending = oldStore.loadTenantOptions()
    oldStore.$dispose()
    oldStore.resetWorkspace()
    delete pinia.state.value[oldStore.$id]
    store = useUserManagementStore()
    resolve({ code: 200, data: [{ id: 7, tenantName: '旧请求' }] })
    await pending
    expect(store.tenantOptions).toEqual([])
    expect(store.currentUser).toEqual({})
    expect(store.relationModalVisible).toBe(false)
  })
})
