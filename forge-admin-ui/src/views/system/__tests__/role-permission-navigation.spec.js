import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { resolveRoleFieldTarget } from '@/views/system/components/role-permission-field-target'
import {
  buildPermissionNavigationTree,
  buildWorkspaceModules,
  collectPermissionNavigationPages,
  filterPermissionNavigationTree,
  findPermissionNavigationMatch,
  findPermissionNavigationNode,
} from '@/views/system/components/role-permission-model'
import RolePermissionNavigation from '@/views/system/components/RolePermissionNavigation.vue'

describe('role field targets', () => {
  const employee = { objectCode: 'employee', pageComponent: 'employee/index', label: '员工管理', source: 'CODE' }
  const employeeDirectory = { objectCode: 'hr_directory', label: '员工管理', source: 'LOWCODE' }
  const targets = [employee, employeeDirectory]

  it('keeps the menu component and runtime path and binds declared objects by client', () => {
    const menu = (id, detail) => ({ id, resourceName: '员工管理', resourceType: 2, ...detail })
    const pages = buildWorkspaceModules([
      menu(1, { component: '/src/views/employee/index.vue' }),
      menu(2, { path: '/ai/crud-page/hr_directory?appId=1' }),
      menu(3, { path: '/pages/lowcode-runtime?configKey=hr_directory&appId=1' }),
    ]).flatMap(module => module.pages)

    expect(pages.map(page => resolveRoleFieldTarget(page, targets))).toEqual([employee, employeeDirectory, employeeDirectory])
  })

  it('keeps an unregistered same-name page unbound', () => {
    expect(resolveRoleFieldTarget({ name: '员工管理', pageComponent: 'archive/index', routePath: '/archive' }, targets)).toBeUndefined()
    expect(resolveRoleFieldTarget({ routePath: '/ai/crud-page/employee' }, targets)).toBeUndefined()
  })
})

const DropdownStub = {
  props: { options: Array },
  emits: ['select'],
  template: `
    <div>
      <slot />
      <button v-for="option in options" :key="option.key" :data-action="option.key" @click="$emit('select', option.key)">
        {{ option.label }}
      </button>
    </div>
  `,
}

function mountNavigation(overrides = {}) {
  return mount(RolePermissionNavigation, {
    props: {
      navigationTree: [{
        key: 'directory:system',
        label: '系统管理',
        nodeType: 'directory',
        resourceIds: ['1', '2', '3'],
        children: [{
          key: 'directory:user',
          label: '用户目录',
          nodeType: 'directory',
          resourceIds: ['1', '2'],
          children: [{
            key: 'page-navigation:page:user',
            label: '用户管理',
            nodeType: 'page',
            resourceIds: ['1', '2'],
          }],
        }, {
          key: 'page-navigation:page:org',
          label: '组织管理',
          nodeType: 'page',
          resourceIds: ['3'],
        }],
      }],
      checkedKeys: [],
      globalBatchOptions: [
        { key: 'global:all', label: '开放全部菜单和功能权限' },
        { key: 'global:clear', label: '清空全部授权' },
      ],
      ...overrides,
    },
    global: {
      stubs: { Dropdown: DropdownStub },
    },
  })
}

describe('role permission navigation tree', () => {
  function resourceTree() {
    return [{
      id: 1,
      resourceName: '系统管理',
      resourceType: 1,
      children: [{
        id: 2,
        resourceName: '用户管理',
        resourceType: 2,
        visible: 1,
        menuStatus: 1,
        children: [{
          id: 3,
          resourceName: '用户查询',
          resourceType: 3,
          perms: 'system:user:list',
        }],
      }, {
        id: 4,
        resourceName: '隐藏详情',
        resourceType: 2,
        visible: 0,
        menuStatus: 1,
        children: [],
      }, {
        id: 5,
        resourceName: '组织目录',
        resourceType: 1,
        children: [{
          id: 6,
          resourceName: '组织管理',
          resourceType: 2,
          visible: 1,
          menuStatus: 1,
          children: [],
        }],
      }],
    }]
  }

  it('keeps nested directories and puts pages under their menu directory', () => {
    const modules = buildWorkspaceModules(resourceTree())
    const tree = buildPermissionNavigationTree(modules)

    expect(tree.map(node => node.label)).toEqual(['系统管理'])
    expect(tree[0].children.map(node => node.label)).toEqual(['用户管理', '隐藏详情', '组织目录'])
    expect(tree[0].children[2].children.map(node => node.label)).toEqual(['组织管理'])
  })

  it('marks hidden navigation pages without removing their permission resource', () => {
    const modules = buildWorkspaceModules(resourceTree())
    const tree = buildPermissionNavigationTree(modules)
    const hidden = findPermissionNavigationNode(tree, 'page-navigation:page:4')

    expect(hidden?.navigationHidden).toBe(true)
    expect(hidden?.resourceIds).toEqual([4])
  })

  it('groups standalone hidden pages and keeps child pages under their business menu', () => {
    const nodes = [
      { id: 1, resourceType: 2, resourceName: '归档详情', visible: 0 },
      { id: 2, resourceType: 2, resourceName: '申请详情', visible: 0 },
      {
        id: 3,
        resourceType: 2,
        resourceName: '采购管理',
        children: [{ id: 4, resourceType: 2, resourceName: '采购订单', children: [{ id: 5, resourceType: 3, perms: 'purchase:order:edit' }] }],
      },
    ]
    const modules = buildWorkspaceModules(nodes)
    const [business, hiddenGroup] = buildPermissionNavigationTree(modules)

    expect(business.label).toBe('采购管理')
    expect(business.children.map(node => node.label)).toEqual(['采购订单'])
    expect(business.resourceIds).toEqual([4, 5])
    expect(hiddenGroup.label).toBe('隐藏入口')
    expect(hiddenGroup.resourceIds).toEqual([1, 2])
    expect(collectPermissionNavigationPages(hiddenGroup, new Map(modules.map(module => [module.key, module]))).map(page => page.key))
      .toEqual(['page:1', 'page:2'])
  })

  it('keeps the directory context when searching for a nested page', () => {
    const modules = buildWorkspaceModules(resourceTree())
    const tree = buildPermissionNavigationTree(modules)
    const filtered = filterPermissionNavigationTree(tree, '组织管理')

    expect(filtered).toHaveLength(1)
    expect(filtered[0].label).toBe('系统管理')
    expect(filtered[0].children[0].label).toBe('组织目录')
    expect(filtered[0].children[0].children[0].label).toBe('组织管理')
  })

  it('selects the matching page when a search term identifies a page', () => {
    const modules = buildWorkspaceModules(resourceTree())
    const tree = buildPermissionNavigationTree(modules)

    expect(findPermissionNavigationMatch(tree, '组织管理')?.label).toBe('组织管理')
  })

  it('binds listSysRegion data scope to 行政区划 menu when perms are empty', () => {
    const modules = buildWorkspaceModules([{
      id: 9091,
      resourceName: '行政区划',
      resourceType: 2,
      path: '/system/region',
      component: 'system/region',
      perms: null,
      visible: 1,
      menuStatus: 1,
      children: [],
    }, {
      id: 100,
      resourceName: '角色管理',
      resourceType: 2,
      path: '/system/role',
      component: 'system/role',
      perms: null,
      visible: 1,
      menuStatus: 1,
      children: [],
    }], [{
      moduleCode: 'system:listSysRegion',
      moduleName: '查询行政区划',
      supportSelf: false,
      supportOrg: false,
      supportRegion: true,
      supportTenant: false,
    }, {
      moduleCode: 'system:dept:list',
      moduleName: '组织列表查询',
      supportOrg: true,
    }])
    const pages = modules.flatMap(module => module.pages)
    const regionPage = pages.find(item => item.name === '行政区划')
    const rolePage = pages.find(item => item.name === '角色管理')
    expect(regionPage?.moduleCode).toBe('system:listSysRegion')
    expect(regionPage?.dataScopeModule?.supportRegion).toBe(true)
    expect(rolePage?.moduleCode).toBeFalsy()
    expect(pages.some(page => page.moduleCode === 'system:dept:list' && page.name === '组织列表查询')).toBe(true)
  })
})

describe('role permission navigation interactions', () => {
  it('shows status while browsing and grants every resource when a directory is checked', async () => {
    const wrapper = mountNavigation({ checkedKeys: ['1'] })
    await flushPromises()

    expect(wrapper.find('.permission-tree-item__check').exists()).toBe(false)
    expect(wrapper.get('.permission-tree-item__status').attributes('aria-label')).toBe('部分授权')
    await wrapper.get('[aria-label="勾选授权"]').trigger('click')

    const rootCheckbox = wrapper.get('.permission-tree-item__check')
    expect(rootCheckbox.attributes('aria-checked')).toBe('mixed')

    await rootCheckbox.trigger('click')
    const updates = wrapper.emitted('update:checked-keys') || []
    expect(updates.at(-1)?.[0]).toEqual(['1', '2', '3'])
    expect(wrapper.emitted('update:selected-key')).toBeUndefined()
  })

  it('filters without changing the selected page and navigates when Enter is pressed', async () => {
    const wrapper = mountNavigation()
    const search = wrapper.get('input[placeholder="搜索目录或页面"]')

    await search.setValue('用户管理')
    expect(wrapper.emitted('update:selected-key')).toBeUndefined()

    await search.trigger('keyup.enter')
    expect(wrapper.emitted('update:selected-key')).toEqual([['page-navigation:page:user']])
  })

  it('expands and collapses all visible directories', async () => {
    const wrapper = mountNavigation()
    await flushPromises()

    await wrapper.get('[aria-label="展开全部目录"]').trigger('click')
    expect(wrapper.findAll('.n-tree-node-switcher--expanded')).toHaveLength(2)

    await wrapper.get('[aria-label="收起全部目录"]').trigger('click')
    expect(wrapper.findAll('.n-tree-node-switcher--expanded')).toHaveLength(0)
  })

  it('does not expand unrelated directories when selecting a first-level directory', async () => {
    const wrapper = mountNavigation({
      selectedKey: 'directory:system',
      navigationTree: [
        {
          key: 'directory:system',
          label: '系统管理',
          nodeType: 'directory',
          resourceIds: ['1'],
          children: [{
            key: 'page-navigation:page:user',
            label: '用户管理',
            nodeType: 'page',
            resourceIds: ['1'],
          }],
        },
        {
          key: 'directory:organization',
          label: '组织管理',
          nodeType: 'directory',
          resourceIds: ['2'],
          children: [{
            key: 'page-navigation:page:organization',
            label: '组织列表',
            nodeType: 'page',
            resourceIds: ['2'],
          }],
        },
      ],
    })
    await flushPromises()

    await wrapper.setProps({ selectedKey: 'directory:organization' })
    expect(wrapper.findAll('.n-tree-node-switcher--expanded')).toHaveLength(0)
  })

  it('emits global select and clear actions from the sidebar', async () => {
    const wrapper = mountNavigation()
    await flushPromises()

    await wrapper.get('[data-action="global:all"]').trigger('click')
    await wrapper.get('[data-action="global:clear"]').trigger('click')

    expect(wrapper.emitted('globalAction')).toEqual([['global:all'], ['global:clear']])
  })
})
