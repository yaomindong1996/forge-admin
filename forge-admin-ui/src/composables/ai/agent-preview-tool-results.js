export function createPreviewToolCall(data) {
  return {
    callId: data.toolCallId || '',
    name: data.tool || '工具',
    label: data.label || data.tool || '工具',
    source: data.source || '',
    args: data.args ?? '',
    result: '',
    status: 'running',
    error: '',
  }
}

export function appendPreviewToolResult(tools, content) {
  const item = [...tools].reverse().find(tool => tool.status === 'running')
  if (item)
    item.result = `${item.result || ''}${content || ''}`
}

export function completePreviewToolCall(tools, data, treatErrorFieldAsFailure = false) {
  const item = [...tools].reverse().find((tool) => {
    if (data.toolCallId && tool.callId)
      return tool.callId === data.toolCallId
    return tool.name === data.tool && tool.status === 'running'
  })
  if (item) {
    const failed = data.success === false
    item.status = failed || (treatErrorFieldAsFailure && data.error) ? 'error' : 'done'
    item.error = failed ? '工具执行失败' : ''
  }
}
