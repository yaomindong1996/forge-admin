import { defineStore } from 'pinia'
import { reactive, ref, watch } from 'vue'
import { engineStop, hubAgents, hubRoute, hubTodos, streamEngineChat } from '@/api/ai'
import { appendPreviewToolResult, completePreviewToolCall, createPreviewToolCall } from '@/composables/ai/agent-preview-tool-results'
import { resolveAgentRunResources } from '@/composables/ai/agent-run-resources'
import { assistantLocalTurn } from '@/composables/ai/assistant-local-turn'
import { messageWithPageContext } from '@/composables/ai/assistant-page-context'
import { useAuthStore, useUserStore } from '@/store'
import { generateUUID } from '@/utils'

export const useHubAssistantStore = defineStore('hub-assistant', () => {
  const auth = useAuthStore()
  const user = useUserStore()

  const turns = ref([])
  const draft = ref('')
  const busy = ref(false)
  const agents = ref([])
  const selectedAgentCode = ref(null)
  let activeStream = null
  let activeSessionId = ''

  watch(() => [auth.accessToken, user.userId], () => {
    clear()
    agents.value = []
    selectedAgentCode.value = null
  })

  async function loadAgents() {
    try {
      const res = await hubAgents()
      agents.value = res.code === 200 && Array.isArray(res.data) ? res.data : []
    }
    catch {
      agents.value = []
    }
  }

  function stopStreaming() {
    if (activeStream) {
      activeStream.abort()
      activeStream = null
    }
    if (activeSessionId) {
      engineStop(activeSessionId).catch(() => {})
      activeSessionId = ''
    }
    const last = turns.value[turns.value.length - 1]
    if (last && last.status === 'streaming')
      last.status = 'stopped'
    busy.value = false
  }

  function clear() {
    stopStreaming()
    turns.value = []
    draft.value = ''
  }

  function findPreviousAgentCode() {
    for (let i = turns.value.length - 1; i >= 0; i -= 1) {
      const item = turns.value[i]
      if (item.agent?.code && item.status === 'done')
        return item.agent.code
    }
    return undefined
  }

  function enrichAgent(agent) {
    if (!agent?.code)
      return agent
    const catalog = agents.value.find(item => item.code === agent.code)
    if (!catalog)
      return agent
    return {
      ...catalog,
      ...agent,
      id: agent.id || catalog.id,
      name: agent.name || catalog.name,
      description: agent.description || catalog.description,
    }
  }

  function markFirstToken(turn) {
    if (turn.firstTokenMs == null && turn._startedAt != null)
      turn.firstTokenMs = Date.now() - turn._startedAt
  }

  function finishTurnTiming(turn) {
    if (turn.totalMs == null && turn._startedAt != null)
      turn.totalMs = Date.now() - turn._startedAt
  }

  function applyHubStreamEvent(turn, type, data) {
    switch (type) {
      case 'TEXT_BLOCK_DELTA':
        if (data?.text) {
          markFirstToken(turn)
          turn.answer += data.text
        }
        break
      case 'THINKING_BLOCK_DELTA':
        if (data?.text) {
          markFirstToken(turn)
          turn.thinking = `${turn.thinking || ''}${data.text}`
        }
        break
      case 'TOOL_CALL_START':
        if (data?.tool)
          turn.tools.push(createPreviewToolCall(data))
        break
      case 'TOOL_RESULT_TEXT_DELTA':
      case 'TOOL_RESULT_DATA_DELTA':
        appendPreviewToolResult(turn.tools, data?.content)
        break
      case 'TOOL_RESULT_END':
        if (data?.toolCallId || data?.tool)
          completePreviewToolCall(turn.tools, data, true)
        break
      case 'MODEL_CALL_END':
        if (data?.usage?.totalTokens != null)
          turn.tokenUsage = data.usage.totalTokens
        break
      default:
        applyHubTerminalEvent(turn, type, data)
    }
  }

  function applyHubTerminalEvent(turn, type, data) {
    if (type === 'AGENT_END') {
      if (data?.error) {
        turn.status = 'error'
        turn.error = data.error
      }
      else if (data?.aborted) {
        turn.status = 'stopped'
      }
      finishTurnTiming(turn)
    }
    else if ((type === 'ERROR' || type === 'error') && (data?.message || data?.error)) {
      turn.status = 'error'
      turn.error = data.message || data.error
      finishTurnTiming(turn)
    }
  }

  function startAgentStream(turn, agent) {
    const resolved = enrichAgent(agent)
    const sessionId = turn.sessionId || generateUUID()
    turn.sessionId = sessionId
    turn.agent = resolved
    turn.status = 'streaming'
    turn.resources = turn.resources || { skills: [], knowledge: [] }
    turn._startedAt = Date.now()
    turn.firstTokenMs = null
    turn.totalMs = null
    turn.tokenUsage = null
    activeSessionId = sessionId

    // 异步挂载本轮技能资料 / 知识库摘要（不阻塞开流）
    if (resolved?.id) {
      void resolveAgentRunResources({ agentId: resolved.id }).then((resources) => {
        if (turn.sessionId === sessionId)
          turn.resources = resources
      })
    }

    activeStream = streamEngineChat(
      {
        agentCode: resolved?.code || agent?.code,
        sessionId,
        message: messageWithPageContext(turn.question, turn.page),
      },
      (type, data) => applyHubStreamEvent(turn, type, data),
      () => {
        activeStream = null
        activeSessionId = ''
        finishTurnTiming(turn)
        if (turn.status === 'streaming')
          turn.status = turn.answer.trim() ? 'done' : 'error'
        if (turn.status === 'error' && !turn.error)
          turn.error = '智能体未返回正文，请重试。'
        busy.value = false
      },
      (err) => {
        activeStream = null
        activeSessionId = ''
        finishTurnTiming(turn)
        turn.status = 'error'
        turn.error = err?.message || '智能体对话失败'
        busy.value = false
      },
    )
  }

  async function resolveTodoPlan(plan) {
    if (plan.todos) {
      return {
        ...plan.todos,
        items: plan.todos.items || plan.todos.records || [],
      }
    }
    const response = await hubTodos({ pageNum: 1, pageSize: 10 })
    const page = response?.code === 200 && response.data ? response.data : null
    if (!page)
      return { available: false, total: 0, items: [], message: response?.msg || '待办列表加载失败' }
    return {
      available: page.available,
      total: Number(page.total || 0),
      items: page.items || page.records || [],
      message: page.message,
    }
  }

  async function applyRoutingPlan(turn, plan) {
    turn.kind = plan.kind
    if (plan.kind === 'CHAT' && plan.agent?.code) {
      startAgentStream(turn, plan.agent)
      return
    }
    if (plan.kind === 'TODO') {
      turn.todos = await resolveTodoPlan(plan)
    }
    else if (plan.kind === 'CLARIFY') {
      turn.answer = plan.notice || plan.message || '请选择要对话的智能体：'
      turn.candidates = plan.candidates?.length ? plan.candidates : [...agents.value]
    }
    else {
      turn.answer = plan.notice || plan.message || '暂无可用智能体，请先在「智能体」页面启用智能体。'
    }
    turn.status = 'done'
    busy.value = false
  }

  function createConversationTurn(question, forcedAgent, context) {
    // 必须用 reactive：push 前的 plain object 若继续拿来做 answer +=，会绕过 Proxy，
    // 界面要等到 status 等其它字段变化才整篇刷新 →「看起来没流式」。
    return reactive({
      id: generateUUID(),
      question,
      kind: 'CHAT',
      agent: forcedAgent || null,
      candidates: [],
      todos: null,
      answer: '',
      thinking: '',
      tools: [],
      resources: { skills: [], knowledge: [] },
      guide: null,
      page: context?.page || null,
      sessionId: '',
      status: 'routing',
      error: '',
      firstTokenMs: null,
      totalMs: null,
      tokenUsage: null,
      _startedAt: null,
    })
  }

  function resolveDirectAgent(forcedAgent) {
    if (forcedAgent?.code)
      return forcedAgent
    const code = selectedAgentCode.value
    return code ? agents.value.find(agent => agent.code === code) : null
  }

  async function send(rawText, forcedAgent = null, context = null) {
    const question = String(rawText ?? draft.value).trim()
    if (!question || busy.value)
      return

    draft.value = ''
    busy.value = true
    const turn = createConversationTurn(question, forcedAgent, context)
    turns.value.push(turn)

    if (!forcedAgent?.code) {
      const local = assistantLocalTurn(question, context || {})
      if (local.resolve) {
        turn.kind = 'GUIDE'
        Object.assign(turn, await local.resolve())
        turn.status = 'done'
        busy.value = false
        return
      }
    }

    const directAgent = resolveDirectAgent(forcedAgent)
    if (directAgent) {
      startAgentStream(turn, directAgent)
      return
    }

    try {
      const res = await hubRoute({
        message: question,
        previousAgentCode: findPreviousAgentCode(),
      })
      if (res.code !== 200 || !res.data)
        throw new Error(res.msg || '助手路由失败')

      await applyRoutingPlan(turn, res.data)
    }
    catch (err) {
      turn.status = 'error'
      turn.error = err?.message || '请求失败，请稍后重试'
      busy.value = false
    }
  }

  return {
    turns,
    draft,
    busy,
    agents,
    selectedAgentCode,
    loadAgents,
    send,
    stopStreaming,
    clear,
  }
})
