export const INHERIT_LEVEL = 'INHERIT'
export const MASKED_LEVEL = 'MASKED'

export const fieldAccessOptions = [
  { value: INHERIT_LEVEL, label: '沿用默认', icon: 'i-lucide:rotate-ccw' },
  { value: 'EDITABLE', label: '可编辑', icon: 'i-lucide:pencil' },
  { value: 'READ_ONLY', label: '仅查看', icon: 'i-lucide:eye' },
  { value: MASKED_LEVEL, label: '脱敏', icon: 'i-lucide:shield' },
  { value: 'HIDDEN', label: '隐藏', icon: 'i-lucide:eye-off' },
]

export const DEFAULT_MASK_RULE = 'DEFAULT'

export const maskRuleOptions = [
  { value: DEFAULT_MASK_RULE, label: '沿用字段默认规则', description: '沿用原有字段策略，未设置时显示 ****。' },
  { value: 'ALL_STAR', label: '整段星号', description: '将有值的内容显示为 ****。' },
  { value: 'PHONE', label: '手机号', description: '保留前三位和后四位，例如 138****8000。' },
  { value: 'ID_CARD', label: '身份证', description: '保留前四位和后四位，例如 1101**********0123。' },
  { value: 'EMAIL', label: '邮箱', description: '保留首字符和邮箱域名，例如 a****@example.com。' },
  { value: 'NAME', label: '姓名', description: '保留首字符，例如 张**。' },
  { value: 'BANK_CARD', label: '银行卡', description: '保留前四位和后四位，例如 6222********1234。' },
  { value: 'CUSTOM', label: '自定义掩码', description: '用填写的文字替代字段原值。' },
]

export function normalizeFieldAccess(level, maskRule, maskPattern) {
  const rule = level === MASKED_LEVEL && maskRule !== DEFAULT_MASK_RULE ? (maskRule || null) : null
  return { level, maskRule: rule, maskPattern: rule === 'CUSTOM' ? (maskPattern?.trim() || null) : null }
}
