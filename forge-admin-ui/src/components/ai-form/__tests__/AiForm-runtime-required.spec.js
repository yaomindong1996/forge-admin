import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import AiForm from '../AiForm.vue'

vi.mock('vue-router', () => ({
  useRoute: () => ({
    query: {},
    params: {},
    path: '/',
    fullPath: '/',
    name: 'ai-form-runtime-required-test',
  }),
}))
vi.mock('@/api/business-app', () => ({
  queryBusinessRecordSelector: vi.fn(),
}))

beforeEach(() => setActivePinia(createPinia()))

const validatingFormStub = {
  name: 'NForm',
  props: ['model', 'rules'],
  methods: {
    validate() {
      const rules = this.rules || {}
      for (const [field, fieldRules] of Object.entries(rules)) {
        const list = Array.isArray(fieldRules) ? fieldRules : [fieldRules]
        for (const rule of list) {
          const required = rule?.required === true || rule?.__required === true
          const value = this.model?.[field]
          const empty = value === undefined || value === null || value === ''
          if (required && empty)
            return Promise.reject(new Error(rule.message || `${field} required`))
        }
      }
      return Promise.resolve(true)
    },
    restoreValidation() {},
  },
  template: '<form class="n-form-stub"><slot /></form>',
}

const naiveStubs = {
  NForm: validatingFormStub,
  NGrid: { name: 'NGrid', template: '<div class="n-grid-stub"><slot /></div>' },
  NGi: { name: 'NGi', template: '<div class="n-gi-stub"><slot /></div>' },
  NFormItem: { name: 'NFormItem', template: '<div><slot /></div>' },
  NInput: true,
  NSpace: true,
  NButton: true,
  NIcon: true,
  NEmpty: true,
  NModal: true,
}

function mountForm(schema, value) {
  return mount(AiForm, {
    props: { schema, value, showActions: false },
    global: { stubs: naiveStubs },
  })
}

describe('AiForm 运行时必填规则', () => {
  const schema = [
    { field: 'needInvoice', label: '需要发票', type: 'input' },
    {
      field: 'invoiceAmount',
      label: '发票金额',
      type: 'input',
      required: false,
      runtimeRules: [{
        conditions: [{ source: 'formData', field: 'needInvoice', operator: 'eq', value: '1' }],
        effect: { required: true },
      }],
    },
  ]

  it('条件满足时拦截空的运行时必填字段', async () => {
    const wrapper = mountForm(schema, { needInvoice: '1', invoiceAmount: '' })
    await expect(wrapper.vm.validate()).rejects.toThrow('请输入发票金额')
  })

  it('条件不满足时不把运行时必填字段当成必填', async () => {
    const wrapper = mountForm(schema, { needInvoice: '0', invoiceAmount: '' })
    await expect(wrapper.vm.validate()).resolves.toBe(true)
  })

  it('条件规则取消静态必填后允许空值提交', async () => {
    const wrapper = mountForm([
      { field: 'needInvoice', label: '需要发票', type: 'input' },
      {
        field: 'invoiceAmount',
        label: '发票金额',
        type: 'input',
        required: true,
        runtimeRules: [{
          conditions: [{ source: 'formData', field: 'needInvoice', operator: 'eq', value: '0' }],
          effect: { required: false },
        }],
      },
    ], { needInvoice: '0', invoiceAmount: '' })
    await expect(wrapper.vm.validate()).resolves.toBe(true)
  })
})
