import { describe, expect, it } from 'vitest'
import { resolveRuntimeControl } from '../runtime-rules'

/**
 * 复测：输入框1 + 输入框2 都等于 1 时，输入框4 才显示。
 * 对应设计器「一条规则 + 条件关系=且 + 两个条件」。
 */
describe('form visibility AND (input1 & input2 => show input4)', () => {
  const input4 = {
    field: 'fieldInput7',
    label: '输入框 4',
    props: {
      runtimeRules: [{
        id: 'rule_and',
        enabled: true,
        mode: 'all',
        conditions: [
          { source: 'formData', field: 'fieldInput5', operator: 'eq', value: '1' },
          { source: 'formData', field: 'fieldInput6', operator: 'eq', value: '1' },
        ],
        effect: { visible: true, whenUnmatched: 'hidden' },
      }],
    },
  }

  function visible(formData) {
    return resolveRuntimeControl(input4, {
      formData,
      record: formData,
      row: formData,
    }).visible
  }

  it('hides by default', () => {
    expect(visible({})).toBe(false)
  })

  it('stays hidden when only input1 is 1', () => {
    expect(visible({ fieldInput5: '1' })).toBe(false)
  })

  it('stays hidden when only input2 is 1', () => {
    expect(visible({ fieldInput6: '1' })).toBe(false)
  })

  it('shows when both input1 and input2 are 1', () => {
    expect(visible({ fieldInput5: '1', fieldInput6: '1' })).toBe(true)
  })

  it('hides again after clearing one field', () => {
    expect(visible({ fieldInput5: '1', fieldInput6: '1' })).toBe(true)
    expect(visible({ fieldInput5: '1', fieldInput6: '' })).toBe(false)
  })
})
