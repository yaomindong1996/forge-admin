import { flushPromises, mount } from '@vue/test-utils'
import * as naive from 'naive-ui'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useMenuWorkspaceStore } from '@/stores/system/menuWorkspaceStore'
import { buildNavigationTree, getResourceTypeConfig } from '../menu-tree-presentation'
import MenuPage from '../menu.vue'

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn(), getMenu: vi.fn() }))
vi.mock('@/utils', async () => ({
  request: mocks,
  createAutoCodeSync: (await import('@/utils/code-from-label')).createAutoCodeSync,
  isExternal: (await import('@/utils/is')).isExternal,
}))
vi.mock('@/api', () => ({ default: { getMenu: mocks.getMenu } }))
vi.mock('@/store', () => ({
  useUserStore: () => ({ userInfo: { userClient: 'pc' } }),
  usePermissionStore: () => ({ setMenuData: vi.fn() }),
}))
vi.mock('@/utils/menu-route-options', () => ({ getMenuRouteOptions: () => [] }))
vi.mock('@/composables', async () => {
  const { ref } = await import('vue')
  return { useDict: () => ({ dict: ref({
    sys_resource_type: [{ value: '1', label: '目录' }, { value: '2', label: '菜单' }, { value: '3', label: '按钮' }],
    sys_show_hide: [{ value: '1', label: '显示' }, { value: '0', label: '隐藏' }],
  }) }) }
})
vi.mock('@/components/ai-form', () => ({ AiForm: { name: 'AiForm', template: '<div />' } }))
vi.mock('@/components/IconSelector.vue', () => ({ default: { template: '<div />' } }))
vi.mock('@/components/image-upload/index.vue', () => ({ default: { template: '<div />' } }))
vi.mock('@/components/IconRenderer.vue', () => ({ default: { props: ['icon'], template: '<i :class="icon" />' } }))

const resources = [{ id: 1, parentId: 0, resourceName: '系统管理', resourceType: 1, clientCode: 'pc', visible: 1, children: [{ id: 2, parentId: 1, resourceName: '用户管理', resourceType: 2, clientCode: 'pc', visible: 1, path: '/system/user', children: [{ id: 3, parentId: 2, resourceName: '查询用户', resourceType: 3, visible: 1 }] }, { id: 4, parentId: 1, resourceName: '空菜单', resourceType: 2, visible: 0, children: [] }] }]
const directoryWidthKey = 'forge.master-detail.aside-width.system-menu-255'
let wrapper
let resourceFixture
beforeEach(() => {
  vi.clearAllMocks()
  vi.stubGlobal('matchMedia', vi.fn(() => ({ matches: false, addEventListener: vi.fn(), removeEventListener: vi.fn() })))
  setActivePinia(createPinia())
  resourceFixture = structuredClone(resources)
  mocks.get.mockImplementation(async url => ({ code: 200, data: url === '/system/client/list'
    ? [{ clientCode: 'pc', clientName: '管理端' }, { clientCode: 'h5', clientName: '移动端' }]
    : structuredClone(resourceFixture) }))
  mocks.post.mockResolvedValue({ code: 200, data: {} })
  mocks.getMenu.mockResolvedValue({ code: 200, data: [] })
  window.$message = { success: vi.fn(), error: vi.fn(), warning: vi.fn() }
})
afterEach(async () => {
  wrapper?.unmount()
  await flushPromises()
  document.body.innerHTML = ''
  localStorage.removeItem(directoryWidthKey)
  vi.unstubAllGlobals()
})
async function mountPage() {
  wrapper = mount(MenuPage, { attachTo: document.body, global: {
    components: Object.fromEntries(Object.entries(naive).filter(([name]) => /^N[A-Z]/.test(name))),
  } })
  await flushPromises()
  return wrapper.vm
}

async function selectDropdown(label) {
  await flushPromises()
  const option = [...document.querySelectorAll('.n-dropdown-option-body')].find(node => node.textContent.trim() === label)
  expect(option).toBeTruthy()
  option.click()
  await flushPromises()
}

describe('菜单工作台真实组件编排', () => {
  it.each([
    [null, 316],
    ['280', 280],
  ])('目录宽度配置 %s 时使用 %i px', async (savedWidth, expectedWidth) => {
    if (savedWidth)
      localStorage.setItem(directoryWidthKey, savedWidth)
    await mountPage()
    expect(wrapper.get('.menu-workbench-body').element.style.getPropertyValue('--master-detail-aside-width'))
      .toBe(`${expectedWidth}px`)
  })

  it('默认直属列表，名称进入下级，面包屑可以返回且不请求写接口', async () => {
    await mountPage()
    expect(wrapper.findAll('.resource-list-row')).toHaveLength(1)
    await wrapper.find('.resource-name').trigger('click')
    expect(wrapper.findAll('.resource-list-row')).toHaveLength(2)
    expect(wrapper.find('.context-breadcrumbs').text()).toContain('系统管理')
    await wrapper.find('.context-breadcrumbs button').trigger('click')
    expect(wrapper.findAll('.resource-list-row')).toHaveLength(1)
    expect(mocks.post).not.toHaveBeenCalled()
  })
  it('选中叶菜单只展示空下级，并提供编辑本级入口', async () => {
    const vm = await mountPage()
    vm.enterResource(resources[0].children[1])
    await flushPromises()
    expect(wrapper.findAll('.resource-list-row')).toHaveLength(0)
    expect(wrapper.find('.resource-list-empty').text()).toContain('下暂无子资源')
    await wrapper.get('.resource-context__actions button').trigger('click')
    await selectDropdown('编辑本级')
    expect(vm.drawerVisible).toBe(true)
    expect(vm.drawerTitle).toBe('编辑资源')
    expect(vm.formData.resourceName).toBe('空菜单')
  })
  it('详情按需打开，关闭/客户端切换不遗留过期浮层', async () => {
    const vm = await mountPage()
    const workspace = useMenuWorkspaceStore()
    expect(workspace.detailVisible).toBe(false)
    await wrapper.get('button[aria-label="系统管理的更多操作"]').trigger('click')
    await selectDropdown('查看详情')
    expect(workspace.detailVisible).toBe(true)
    expect(document.body.textContent).toContain('编辑资源')
    vm.handleClientTabChange('h5')
    await flushPromises()
    expect(workspace.detailVisible).toBe(false)
  })
  it('筛选只在当前范围递归，重置恢复直属列表', async () => {
    const vm = await mountPage()
    vm.enterResource(resources[0])
    vm.resourceTypeFilter = 3
    await flushPromises()
    expect(vm.activeFilterCount).toBe(1)
    expect(wrapper.find('.resource-list-row').text()).toContain('查询用户')
    vm.resetResourceFilters()
    await flushPromises()
    expect(vm.activeFilterCount).toBe(0)
    expect(wrapper.findAll('.resource-list-row')).toHaveLength(2)
  })
  it('批量动作只在勾选后显示，取消选择不请求删除', async () => {
    const vm = await mountPage()
    expect(wrapper.find('.resource-selection-bar').exists()).toBe(false)
    await wrapper.get('[aria-label="全选当前结果"]').trigger('click')
    expect(wrapper.get('.resource-selection-bar').text()).toContain('已选 1 项')
    await wrapper.get('.resource-selection-bar').trigger('click')
    await flushPromises()
    expect(document.body.textContent).toContain('批量删除')
    await selectDropdown('取消选择')
    expect(wrapper.find('.resource-selection-bar').exists()).toBe(false)
    expect(vm.checkedResourceIds).toEqual([])
    expect(mocks.post).not.toHaveBeenCalled()
  })
  it('新增顶级不继承选中上级，原新增子项仍继承当前节点', async () => {
    const vm = await mountPage()
    vm.enterResource(resources[0].children[0])
    vm.handleAddRoot()
    await flushPromises()
    expect(vm.formData.parentId).toBe(0)
    vm.handleAdd(vm.currentNode)
    await flushPromises()
    expect(vm.formData.parentId).toBe(2)
    expect(mocks.post).not.toHaveBeenCalled()
  })
  it('编辑本级保存后左侧仍选中当前资源，不跳到上一级', async () => {
    const vm = await mountPage()
    vm.enterResource(resources[0].children[1])
    await flushPromises()
    expect(vm.selectedResourceId).toBe(4)
    // 模拟树刷新后按保存结果回定位（与 handleDrawerSubmit 成功分支一致）
    vm.selectSavedResource({ id: 4, parentId: 1, resourceName: '空菜单' })
    expect(vm.selectedResourceId).toBe(4)
    expect(vm.currentNode?.resourceName).toBe('空菜单')
  })
  it('在父级列表编辑子项保存后仍停留在父级上下文', async () => {
    const vm = await mountPage()
    vm.enterResource(resources[0])
    await flushPromises()
    expect(vm.selectedResourceId).toBe(1)
    vm.selectSavedResource({ id: 2, parentId: 1, resourceName: '用户管理' })
    expect(vm.selectedResourceId).toBe(1)
    expect(vm.currentNode?.resourceName).toBe('系统管理')
  })

  it('搜索左树自动展开命中节点，点选前保留原列表', async () => {
    const vm = await mountPage()
    expect(wrapper.find('.nav-tree-name[title="用户管理"]').exists()).toBe(false)
    await wrapper.get('input[aria-label="搜索目录或菜单"]').setValue('用户管理')
    expect(wrapper.get('.nav-tree-name[title="用户管理"]').text()).toBe('用户管理')
    expect(vm.selectedResourceId).toBe(0)
    await wrapper.get('.nav-tree-name[title="用户管理"]').trigger('click')
    expect(vm.selectedResourceId).toBe(2)
    expect(wrapper.get('.resource-list-row').text()).toContain('查询用户')
  })

  it('可从左树直接新增顶级、同级和下级，保持右侧当前目录', async () => {
    const vm = await mountPage()
    vm.enterResource(resources[0].children[1])
    await flushPromises()

    const addRoot = wrapper.findAll('.menu-directory__heading button').find(button => button.attributes('aria-label') === '新增顶级菜单')
    await addRoot.trigger('click')
    expect(vm.formData.parentId).toBe(0)

    vm.drawerVisible = false
    await flushPromises()
    await wrapper.get('button[aria-label="用户管理 目录操作"]').trigger('click')
    await selectDropdown('新增同级')
    expect(vm.formData.parentId).toBe(1)

    vm.drawerVisible = false
    await flushPromises()
    await wrapper.get('button[aria-label="新增下级 用户管理"]').trigger('click')
    expect(vm.formData.parentId).toBe(2)
    expect(vm.selectedResourceId).toBe(4)
    expect(mocks.post).not.toHaveBeenCalled()
  })

  it('用左树编辑另一节点并保存后，保留当前浏览层级', async () => {
    const vm = await mountPage()
    vm.enterResource(resources[0].children[1])
    await flushPromises()
    await wrapper.get('button[aria-label="用户管理 目录操作"]').trigger('click')
    await selectDropdown('编辑本级')
    expect(vm.drawerVisible).toBe(true)
    expect(vm.formData.resourceName).toBe('用户管理')
    await vm.handleDrawerSubmit()
    expect(mocks.post).toHaveBeenCalledWith('/system/resource/edit', expect.objectContaining({ id: 2 }))
    expect(vm.currentNode.id).toBe(4)
  })

  it('新增抽屉不会被延迟返回的左树编辑请求覆盖', async () => {
    const vm = await mountPage()
    let finishEdit
    mocks.post.mockImplementationOnce(() => new Promise((resolve) => {
      finishEdit = resolve
    }))
    const pending = vm.handleDirectoryAction('edit', 2)
    vm.handleAddRoot()
    finishEdit({ code: 200, data: resourceFixture[0].children[0] })
    await pending
    expect(vm.drawerTitle).toBe('新增资源')
    expect(vm.formData.parentId).toBe(0)
    expect(vm.formData.id).toBeUndefined()
  })

  it('从过滤结果删除菜单时仍检查完整树中的按钮和 API 子资源', async () => {
    await mountPage()
    await wrapper.get('input[aria-label="搜索目录或菜单"]').setValue('用户管理')
    await wrapper.get('button[aria-label="用户管理 目录操作"]').trigger('click')
    await selectDropdown('删除')
    expect(window.$message.warning).toHaveBeenCalledWith('请先删除「用户管理」下的 1 个子资源')
    expect(mocks.post).not.toHaveBeenCalled()
  })

  it('编辑排序时只在确认后发一次请求', async () => {
    await mountPage()
    await wrapper.get('button[aria-label="调整 系统管理 排序"]').trigger('click')
    const input = wrapper.get('input[aria-label="系统管理的排序值"]')
    await input.setValue('1')
    await input.setValue('12')
    expect(mocks.post).not.toHaveBeenCalled()
    await input.trigger('keydown', { key: 'Enter' })
    await flushPromises()
    expect(mocks.post).toHaveBeenCalledTimes(1)
    expect(mocks.post).toHaveBeenCalledWith('/system/resource/edit', { id: 1, sort: 12 })
  })

  it('单项移动独立于已勾选资源，目标长 ID 精确透传', async () => {
    const targetId = '2100942720360046593'
    resourceFixture.push({ id: targetId, parentId: 0, resourceName: '目标目录', resourceType: 1, clientCode: 'pc' })
    const vm = await mountPage()
    vm.handleResourceCheckedChange(resourceFixture[0], true)
    vm.handleResourceAction('move', resourceFixture[0].children[1])
    expect(vm.migrationRows.map(row => row.id)).toEqual([4])
    vm.batchMigrateParentId = targetId
    await vm.handleBatchMigrateSubmit()
    expect(mocks.post).toHaveBeenCalledTimes(1)
    expect(mocks.post).toHaveBeenCalledWith('/system/resource/migrateBatch', { ids: [4], parentId: targetId })
    expect(vm.checkedResourceIds).toEqual([1])
    expect(vm.selectedResourceId).toBe(targetId)
  })

  it('快速切换客户端时忽略上一个客户端延迟返回的树', async () => {
    const vm = await mountPage()
    let finishMobile
    mocks.get.mockImplementation((url, options) => options.params.clientCode === 'h5'
      ? new Promise((resolve) => { finishMobile = resolve })
      : Promise.resolve({ code: 200, data: structuredClone(resourceFixture) }))
    vm.handleClientTabChange('h5')
    await flushPromises()
    vm.handleClientTabChange('pc')
    await flushPromises()
    finishMobile({ code: 200, data: [{ id: 5, resourceName: '移动端页面', resourceType: 2 }] })
    await flushPromises()
    expect(vm.currentClientCode).toBe('pc')
    expect(wrapper.get('.resource-list-row').text()).toContain('系统管理')
    expect(vm.loading).toBe(false)
  })
})

describe('菜单树展示规则', () => {
  it('只显示目录/菜单，搜索保留命中祖先，不改变源数据', () => {
    const original = JSON.stringify(resources)
    const tree = buildNavigationTree(resources, '用户')
    expect(tree[0].children).toHaveLength(1)
    expect(tree[0].children[0].children).toBeUndefined()
    expect(tree[0].children[0].isLeaf).toBe(true)
    expect(JSON.stringify(resources)).toBe(original)
  })
  it('语义图标无随机彩色块，未知类型安全回退', () => {
    expect(getResourceTypeConfig(1)).toEqual({ icon: 'i-lucide:folder' })
    expect(getResourceTypeConfig(4)).toEqual({ icon: 'i-lucide:braces' })
    expect(getResourceTypeConfig(null)).toEqual({ icon: 'i-lucide:layers' })
  })
})
