import { readFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'
import { normalizeBusinessProcessSchema } from '@/components/business-process-designer/business-process-schema'
import { normalizeFormDesignerSchema } from '@/views/app-center/components/designer/form-first/formDesignerSchema'
import { unwrapContentPackage } from '../contentPackage'

const dir = join(dirname(fileURLToPath(import.meta.url)), 'fixtures/market')

function read(name) {
  return readFileSync(join(dir, name), 'utf8')
}

describe('expense reimburse package deep validate', () => {
  const bundle = JSON.parse(read('expense-reimburse.forge-app.json'))

  it('embeds publishable approval flow model', () => {
    expect(bundle.flowModels?.map(item => item.modelKey)).toEqual(['market_expense_approval'])
    expect(bundle.flowModels[0].bpmnXml).toContain('BPMNDiagram')
    expect(bundle.flowModels[0].deployOnImport).toBe(true)
  })

  it('normalizes both business processes', () => {
    expect(bundle.processes).toHaveLength(2)
    for (const process of bundle.processes) {
      const normalized = normalizeBusinessProcessSchema(process.businessProcessJson)
      expect(normalized.processCode).toBe(process.processCode)
      expect(normalized.nodes.length).toBeGreaterThanOrEqual(2)
      expect(normalized.edges.length).toBeGreaterThanOrEqual(1)
      expect(normalized.subject.objectCode).toBe('expense_claim')
    }
    const approval = normalizeBusinessProcessSchema(bundle.processes[1].businessProcessJson)
    const approvalNode = approval.nodes.find(n => n.type === 'APPROVAL')
    expect(approvalNode.config.flowModelKey).toBe('market_expense_approval')
    expect(approvalNode.config.statusField).toBe('flowStatus')
  })

  it('normalizes form assets and object forms', () => {
    const formPack = unwrapContentPackage(read('expense-reimburse.form.json'))
    const form = normalizeFormDesignerSchema(formPack.payload)
    expect(form.components.some(c => c.componentKey === 'subTable')).toBe(true)
    for (const asset of bundle.application.options.inAppBuilder.formAssets) {
      expect(normalizeFormDesignerSchema(asset.formDesignerSchema).components.length).toBeGreaterThan(0)
    }
    for (const obj of bundle.objects) {
      expect(normalizeFormDesignerSchema(obj.formDesignerSchema).components.length).toBeGreaterThan(0)
    }
  })

  it('keeps importable page tree with AiCrudPage blocks', () => {
    const builder = bundle.application.options.inAppBuilder
    for (const node of builder.nodes) {
      const page = builder.pages[node.id]
      expect(page).toBeTruthy()
      const items = page.layout.gridLayout.items
      expect(items.length).toBeGreaterThan(0)
    }
    expect(builder.pages.page_expense_apply.layout.gridLayout.items[0].props.formOnly).toBe(true)
    expect(builder.pages.page_expense_list.layout.gridLayout.items[0].blockType).toBe('AiCrudPage')
  })
})
