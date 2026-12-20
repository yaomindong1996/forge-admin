import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import RolePermissionSettings from '@/views/system/components/RolePermissionSettings.vue'

const CheckboxStub = {
  name: 'NCheckbox',
  props: {
    checked: Boolean,
    disabled: Boolean,
  },
  emits: ['update:checked'],
  template: `
    <button
      type="button"
      class="checkbox-stub"
      :disabled="disabled"
      @click="$emit('update:checked', !checked)"
    >
      <slot />
    </button>
  `,
}

function mountSettings(overrides = {}) {
  return mount(RolePermissionSettings, {
    props: {
      checkedKeys: [],
      permissionModules: [{
        key: 'module:order',
        name: '订单',
        pages: [{
          key: 'page:order',
          name: '订单权限',
          accessItem: {
            key: 'access:11',
            resourceIds: ['11'],
          },
          actionItems: [{
            key: 'button:edit',
            label: '编辑',
            sectionKey: 'button',
            resourceIds: ['21'],
            sources: [{ type: 3, kind: 'button', label: '按钮' }],
          }],
          showDataScopePanel: false,
          showFunctionPanel: true,
        }],
      }],
      dataScopeSettings: { defaultDataScope: 5, modules: [] },
      dataScopeOptions: [{ label: '仅本人数据', value: 5 }],
      defaultScopeEditable: false,
      linkPageAndActions: false,
      ...overrides,
    },
    global: {
      stubs: {
        NCheckbox: CheckboxStub,
        NButton: { template: '<button type="button"><slot name="icon" /><slot /></button>' },
        NDropdown: { template: '<div><slot /></div>' },
        NEmpty: { template: '<div class="empty-stub" />' },
        NInput: {
          inheritAttrs: false,
          template: '<input />',
        },
        NTree: { template: '<div class="tree-stub" />' },
        NSkeleton: { template: '<span />' },
        NSwitch: { template: '<button type="button" />' },
      },
    },
  })
}

describe('role permission settings application mode', () => {
  it('keeps actions unchanged when page entry is selected', async () => {
    const wrapper = mountSettings()
    await flushPromises()

    await wrapper.find('.page-card-title .checkbox-stub').trigger('click')

    const updates = wrapper.emitted('update:checkedKeys') || []
    expect(updates.at(-1)?.[0]).toEqual(['11'])
    expect(updates.at(-1)?.[0]).not.toContain('21')
  })

  it('keeps page entry independent when an action is selected', async () => {
    const wrapper = mountSettings()
    await flushPromises()

    await wrapper.find('.function-grid .checkbox-stub').trigger('click')

    const updates = wrapper.emitted('update:checkedKeys') || []
    expect(updates.at(-1)?.[0]).toEqual(['21'])
    expect(updates.at(-1)?.[0]).not.toContain('11')
  })

  it('renders the role default data scope as read-only', async () => {
    const wrapper = mountSettings()
    await flushPromises()

    expect(wrapper.find('.default-scope-button.is-readonly').exists()).toBe(true)
    expect(wrapper.text()).toContain('角色默认：')
    expect(wrapper.text()).toContain('仅本人数据')
  })

  it('explains a legacy page override and lets the user inherit an unset default', async () => {
    const moduleCode = 'ai:business:order'
    const wrapper = mountSettings({
      permissionModules: [{ key: 'orders', name: '订单', pages: [{ name: '订单权限', moduleCode, showFunctionPanel: false }] }],
      dataScopeSettings: { defaultDataScope: null, modules: [{ moduleCode, dataScope: 6, flowRelatedVisible: true }] },
      dataScopeOptions: [{ label: '本组织数据', value: 3 }],
      dataScopeLabels: [{ label: '本租户数据', value: 2 }, { label: '本组织数据', value: 3 }],
    })
    await flushPromises()

    expect(wrapper.get('.scope-current').text()).toContain('页面覆盖本租户数据（历史配置）')
    expect(wrapper.text()).not.toContain('还可查看本人发起')

    await wrapper.findAll('.scope-option').find(option => option.text() === '覆盖为本组织数据').trigger('click')
    const override = wrapper.emitted('update:dataScopeSettings').at(-1)[0]
    expect(override.defaultDataScope).toBeNull()
    expect(override.modules[0].dataScope).toBe(3)
    await wrapper.setProps({ dataScopeSettings: override })
    expect(wrapper.get('.scope-current').text()).toContain('页面覆盖本组织数据')

    await wrapper.findAll('.scope-option').find(option => option.text() === '继承角色默认（未设置）').trigger('click')
    const inherited = wrapper.emitted('update:dataScopeSettings').at(-1)[0]
    expect(inherited.modules[0].dataScope).toBeNull()
    await wrapper.setProps({ dataScopeSettings: inherited })
    expect(wrapper.get('.scope-current').text()).toContain('继承角色默认未设置')
  })
})
