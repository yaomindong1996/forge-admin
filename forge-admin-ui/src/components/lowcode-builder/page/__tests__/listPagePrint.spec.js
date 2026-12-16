import { describe, expect, it, vi } from 'vitest'
import {
  buildListPrintHtml,
  formatListPrintCell,
  openListPrintWindow,
  resolveListPrintColumns,
} from '../listPagePrint.js'

describe('listPagePrint', () => {
  const columns = [
    { key: 'name', title: '名称' },
    { key: 'amount', title: '金额' },
    { key: 'actions', title: '操作' },
    { type: 'selection' },
  ]
  const rows = [
    { name: '差旅', amount: 120, secret: 'x' },
    { name: '办公', amount: null },
  ]

  it('drops action/selection columns', () => {
    expect(resolveListPrintColumns(columns).map(c => c.key || c.title)).toEqual(['name', 'amount'])
  })

  it('formats cell values safely', () => {
    expect(formatListPrintCell(rows[0], { key: 'name' })).toBe('差旅')
    expect(formatListPrintCell(rows[1], { key: 'amount' })).toBe('')
    expect(formatListPrintCell({ meta: { a: 1 } }, { key: 'meta' })).toBe('{"a":1}')
  })

  it('builds printable html with current rows', () => {
    const html = buildListPrintHtml({
      title: '报销台账',
      columns,
      rows,
      printedAt: new Date('2026-12-16T08:00:00'),
    })
    expect(html).toContain('报销台账')
    expect(html).toContain('共 2 条')
    expect(html).toContain('差旅')
    expect(html).toContain('办公')
    expect(html).not.toContain('操作')
    expect(html).not.toContain('secret')
  })

  it('opens print window and triggers print', () => {
    const print = vi.fn()
    const popup = {
      document: { open: vi.fn(), write: vi.fn(), close: vi.fn() },
      focus: vi.fn(),
      print,
    }
    const openWindow = vi.fn(() => popup)
    vi.useFakeTimers()
    const ok = openListPrintWindow({
      title: '列表',
      columns,
      rows,
      openWindow,
      autoPrint: true,
    })
    expect(ok).toBe(true)
    expect(openWindow).toHaveBeenCalled()
    expect(popup.document.write).toHaveBeenCalled()
    vi.runAllTimers()
    expect(print).toHaveBeenCalled()
    vi.useRealTimers()
  })

  it('returns false when popup blocked', () => {
    expect(openListPrintWindow({
      title: '列表',
      columns,
      rows,
      openWindow: () => null,
    })).toBe(false)
  })
})
