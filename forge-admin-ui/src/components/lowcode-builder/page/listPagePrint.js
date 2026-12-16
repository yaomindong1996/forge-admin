/**
 * 列表页轻量打印：把当前筛选结果（页内表格数据）打成可打印 HTML。
 * 不走模板中心；单行/详情打印仍用 /print/preview。
 */

const SKIP_COLUMN_KEYS = new Set(['action', 'actions', 'operation', 'operations', 'selection', '__selection'])

export function isListPrintColumn(column = {}) {
  const key = String(column?.prop || column?.key || column?.dataIndex || '').trim()
  const title = String(column?.label || column?.title || '').trim()
  if (!key && !title)
    return false
  if (SKIP_COLUMN_KEYS.has(key) || title === '操作')
    return false
  if (column?.type === 'selection' || column?.type === 'expand')
    return false
  return true
}

export function resolveListPrintColumns(columns = []) {
  return (Array.isArray(columns) ? columns : []).filter(isListPrintColumn)
}

export function formatListPrintCell(row = {}, column = {}) {
  const key = String(column?.prop || column?.key || column?.dataIndex || '').trim()
  if (!key)
    return ''
  const raw = row?.[key]
  if (raw == null)
    return ''
  if (typeof raw === 'object') {
    try {
      return JSON.stringify(raw)
    }
    catch {
      return String(raw)
    }
  }
  return String(raw)
}

function escapeHtml(value = '') {
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

export function buildListPrintHtml({
  title = '列表打印',
  columns = [],
  rows = [],
  printedAt = new Date(),
} = {}) {
  const printColumns = resolveListPrintColumns(columns)
  const safeRows = Array.isArray(rows) ? rows : []
  const head = printColumns
    .map(col => `<th>${escapeHtml(col.label || col.title || col.prop || col.key || '')}</th>`)
    .join('')
  const body = safeRows.map((row) => {
    const cells = printColumns
      .map(col => `<td>${escapeHtml(formatListPrintCell(row, col))}</td>`)
      .join('')
    return `<tr>${cells}</tr>`
  }).join('')
  const when = printedAt instanceof Date ? printedAt.toLocaleString() : String(printedAt || '')
  return `<!doctype html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <title>${escapeHtml(title)}</title>
  <style>
    body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif; color: #111; margin: 16px; }
    h1 { font-size: 16px; margin: 0 0 8px; font-weight: 600; }
    .meta { font-size: 12px; color: #666; margin-bottom: 12px; }
    table { width: 100%; border-collapse: collapse; font-size: 12px; }
    th, td { border: 1px solid #ccc; padding: 6px 8px; text-align: left; vertical-align: top; word-break: break-word; }
    th { background: #f5f5f5; font-weight: 600; }
    @media print {
      body { margin: 0; }
      @page { margin: 12mm; }
    }
  </style>
</head>
<body>
  <h1>${escapeHtml(title)}</h1>
  <div class="meta">共 ${safeRows.length} 条 · ${escapeHtml(when)}</div>
  <table>
    <thead><tr>${head || '<th>—</th>'}</tr></thead>
    <tbody>${body || '<tr><td colspan="' + Math.max(printColumns.length, 1) + '">暂无数据</td></tr>'}</tbody>
  </table>
</body>
</html>`
}

/**
 * 打开打印窗口并触发打印。返回 false 表示弹窗被拦或无数据可打。
 */
export function openListPrintWindow({
  title,
  columns,
  rows,
  printedAt,
  openWindow = window.open.bind(window),
  autoPrint = true,
} = {}) {
  const html = buildListPrintHtml({ title, columns, rows, printedAt })
  const popup = openWindow('', '_blank', 'noopener,noreferrer')
  if (!popup)
    return false
  popup.document.open()
  popup.document.write(html)
  popup.document.close()
  if (autoPrint) {
    popup.focus()
    setTimeout(() => {
      try {
        popup.print()
      }
      catch {
        // ignore
      }
    }, 200)
  }
  return true
}
