<template>
  <div class="message-notification-wrapper">
    <NBadge
      type="error"
      :value="totalUnreadCount"
      :max="99"
      :show="totalUnreadCount > 0"
      :offset="[-5, 5]"
    >
      <button class="notification-trigger" type="button" :aria-label="`通知中心，${totalUnreadCount} 条未读`" title="通知中心" @click="openPanel">
        <i class="i-material-symbols:notifications-outline" aria-hidden="true" />
      </button>
    </NBadge>

    <NDrawer
      v-model:show="showPanel"
      placement="right"
      :width="panelWidth"
      class="message-center-drawer"
      :style="{ background: 'transparent', color: 'var(--text-primary)' }"
    >
      <div class="message-center">
        <header class="message-center-header">
          <div class="message-center-title">
            <span class="title-icon" aria-hidden="true">
              <i class="i-material-symbols:notifications-outline" />
            </span>
            <h2>通知中心</h2>
          </div>
          <button class="icon-button" type="button" aria-label="关闭通知中心" @click="showPanel = false">
            <i class="i-material-symbols:close" />
          </button>
        </header>

        <div class="message-tabs-row">
          <div class="message-tabs" role="tablist" aria-label="通知分类">
            <button
              v-for="tab in tabs"
              :key="tab.key"
              class="message-tab"
              :class="{ active: activeTab === tab.key }"
              type="button"
              role="tab"
              :aria-selected="activeTab === tab.key"
              @click="activeTab = tab.key"
            >
              <span>{{ tab.label }}</span>
              <span v-if="tab.showCount && tab.count > 0" class="tab-count">{{ tab.count > 99 ? '99+' : tab.count }}</span>
            </button>
          </div>
          <button class="tab-action" type="button" title="刷新通知" @click="initData">
            <i class="i-material-symbols:refresh" />
          </button>
        </div>

        <div class="message-filter-row">
          <NSelect v-model:value="readState" :options="readOptions" size="small" aria-label="阅读状态" />
          <NSelect
            v-model:value="rangeDays"
            :options="rangeOptions"
            size="small"
            class="range-select"
            aria-label="通知时间范围"
          />
        </div>

        <p class="notification-hint">
          未读数包含全部时间；公告打开详情后标记已读。
        </p>
        <NAlert v-if="messageError || noticeStore.error" type="warning" :show-icon="false" class="notification-error">
          {{ [messageError, noticeStore.error].filter(Boolean).join('；') }}
          <NButton text type="primary" @click="initData">
            重试
          </NButton>
        </NAlert>
        <NScrollbar class="message-scrollbar">
          <div v-if="loading || noticeStore.loading" class="message-loading">
            <NSpin size="small" />
          </div>

          <div v-else-if="filteredMessages.length > 0" class="message-list">
            <article
              v-for="msg in filteredMessages"
              :key="msg.key"
              class="message-card"
              :class="[
                `kind-${getMessageKind(msg)}`,
                { unread: msg.readFlag === 0 },
              ]"
              role="button"
              tabindex="0"
              @keydown.enter="handleMessageClick(msg)"
              @keydown.space.prevent="handleMessageClick(msg)"
              @click="handleMessageClick(msg)"
            >
              <div class="message-icon" :class="`kind-${getMessageKind(msg)}`" aria-hidden="true">
                <i :class="getMessageIcon(msg)" />
              </div>

              <div class="message-content">
                <div class="message-meta">
                  <span class="message-kind-tag" :class="`kind-${getMessageKind(msg)}`">{{ getMessageCategory(msg) }}</span>
                  <time>{{ formatMessageTime(msg.createTime) }}</time>
                </div>
                <h3>
                  <span v-if="msg.readFlag === 0" class="unread-dot" aria-hidden="true" />
                  {{ msg.title || '消息通知' }}
                </h3>
                <p v-if="getMessagePreview(msg)">
                  {{ getMessagePreview(msg) }}
                </p>

                <div v-if="isApprovalMessage(msg)" class="approval-meta">
                  <span class="approval-meta-item">
                    <i class="i-material-symbols:description-outline" aria-hidden="true" />
                    任务编号：{{ msg.bizKey || '-' }}
                  </span>
                  <span class="approval-meta-item" :class="{ unread: msg.readFlag === 0, read: msg.readFlag !== 0 }">
                    <i :class="msg.readFlag === 0 ? 'i-material-symbols:mark-email-unread-outline' : 'i-material-symbols:check-circle-outline'" aria-hidden="true" />
                    状态：{{ msg.readFlag === 0 ? '未读' : '已读' }}
                  </span>
                </div>

                <div
                  v-if="msg.source === 'notice' || isPendingApprovalMessage(msg) || (msg.source !== 'notice' && msg.readFlag === 0)"
                  class="message-card-actions"
                  @click.stop
                  @keydown.stop
                >
                  <NButton v-if="msg.source === 'notice'" text type="primary" size="tiny" @click="handleMessageClick(msg)">
                    阅读公告
                  </NButton>
                  <NButton
                    v-if="isPendingApprovalMessage(msg)"
                    type="primary"
                    size="tiny"
                    @click="openApproval(msg)"
                  >
                    去审批
                  </NButton>
                  <NButton
                    v-if="msg.source !== 'notice' && msg.readFlag === 0 && !isPendingApprovalMessage(msg)"
                    size="tiny"
                    quaternary
                    @click="markRead(msg)"
                  >
                    标记已读
                  </NButton>
                </div>
              </div>
            </article>
          </div>

          <NEmpty v-else description="暂无符合条件的通知" class="message-empty" />
          <div v-if="hasMore" class="load-more">
            <button class="load-more-text" type="button" :disabled="loading || noticeStore.loading" @click="loadMore">
              <NSpin v-if="loading || noticeStore.loading" :size="12" />
              <template v-else>
                加载更多
              </template>
            </button>
          </div>
        </NScrollbar>

        <footer class="message-center-footer">
          <button class="footer-link" type="button" @click="handleViewAll">
            {{ activeTab === 'notice' ? '查看全部公告' : '查看全部消息' }}
            <i class="i-material-symbols:chevron-right" aria-hidden="true" />
          </button>
          <NButton
            v-if="activeTab !== 'notice'"
            type="primary"
            size="small"
            title="仅标记个人消息，不包含公告"
            :disabled="unreadCount <= 0"
            @click="handleMarkAllRead"
          >
            <template #icon>
              <i class="i-material-symbols:done-all" />
            </template>
            消息全部已读
          </NButton>
        </footer>
      </div>
    </NDrawer>
  </div>
</template>

<script setup>
import { NAlert, NBadge, NButton, NDrawer, NEmpty, NScrollbar, NSelect, NSpin } from 'naive-ui'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import messageApi from '@/api/message'
import { useNoticeStore } from '@/stores/system/noticeStore'
import {
  filterNotifications,
  isFlowApprovalMessage,
  isPendingFlowApprovalMessage,
  mergeMessageNavigationTarget,
  mergeNotifications,
  parseNotificationDate,
} from './message-notification-utils'

const props = defineProps({
  messageRoute: {
    type: [String, Object],
    default: '',
  },
  todoRoute: {
    type: [String, Object],
    default: '',
  },
  doneRoute: {
    type: [String, Object],
    default: '',
  },
})

const router = useRouter()
const noticeStore = useNoticeStore()
const unreadCount = ref(0)
const messages = ref([])
const showPanel = ref(false)
const loading = ref(false)
const activeTab = ref('all')
const readState = ref('all')
const rangeDays = ref(0)
const bizTypeOptions = ref([])
const panelWidth = 'min(460px, 100vw)'
const messageError = ref('')
const messagePage = ref(0)
const messageTotal = ref(0)
let requestSequence = 0
const totalUnreadCount = computed(() => unreadCount.value + noticeStore.unreadCount)
const hasMore = computed(() => activeTab.value === 'notice'
  ? noticeStore.hasMore
  : activeTab.value === 'all' ? noticeStore.hasMore || messages.value.length < messageTotal.value : messages.value.length < messageTotal.value)
const readOptions = [
  { label: '全部状态', value: 'all' },
  { label: '未读', value: 0 },
  { label: '已读', value: 1 },
]

const rangeOptions = [
  { label: '近30天', value: 30 },
  { label: '近90天', value: 90 },
  { label: '近180天', value: 180 },
  { label: '全部时间', value: 0 },
]

const tabs = computed(() => [
  { key: 'all', label: '全部', count: totalUnreadCount.value, showCount: true },
  { key: 'approval', label: '审批' },
  { key: 'notice', label: '公告', count: noticeStore.unreadCount, showCount: true },
  { key: 'other', label: '其他消息' },
])
const entries = computed(() => mergeNotifications(messages.value, noticeStore.notices, noticeStore.isUnread))
const filteredMessages = computed(() => filterNotifications(entries.value, activeTab.value, readState.value, rangeDays.value))

function isApprovalMessage(msg) {
  return isFlowApprovalMessage(msg)
}

function isPendingApprovalMessage(msg) {
  return isPendingFlowApprovalMessage(msg)
}

function getMessageKind(msg) {
  if (isApprovalMessage(msg))
    return 'approval'
  return msg.source === 'notice' ? 'notice' : 'other'
}

function getMessageCategory(msg) {
  if (getMessageKind(msg) === 'approval')
    return '审批'
  return getMessageKind(msg) === 'notice' ? '公告' : '其他消息'
}

function getMessageIcon(msg) {
  const kind = getMessageKind(msg)
  if (kind === 'notice')
    return 'i-material-symbols:campaign-outline'
  if (kind === 'approval')
    return 'i-material-symbols:approval-delegation-outline'
  return 'i-material-symbols:mail-outline'
}

function getMessagePreview(msg) {
  const preview = String(msg?.preview || '').trim()
  if (preview)
    return preview
  if (isApprovalMessage(msg))
    return msg?.title ? `您有一个待办任务需要处理：${msg.title}` : '您有一个待办任务需要处理'
  return ''
}

function formatMessageTime(value) {
  const date = parseNotificationDate(value)
  if (!date)
    return ''
  const month = `${date.getMonth() + 1}`.padStart(2, '0')
  const day = `${date.getDate()}`.padStart(2, '0')
  const hour = `${date.getHours()}`.padStart(2, '0')
  const minute = `${date.getMinutes()}`.padStart(2, '0')
  return `${month}月${day}日 ${hour}:${minute}`
}

async function fetchUnreadCount() {
  const context = noticeStore.contextVersion
  const res = await messageApi.getUnreadCount()
  if (res.code === 200 && context === noticeStore.contextVersion)
    unreadCount.value = Number(res.data?.totalCount) || 0
}

async function fetchMessages(append = false) {
  const sequence = ++requestSequence
  const context = noticeStore.contextVersion
  const page = append ? messagePage.value + 1 : 1
  loading.value = true
  messageError.value = ''
  try {
    const res = await messageApi.getMessagePage({}, page, 50)
    if (context !== noticeStore.contextVersion || sequence !== requestSequence)
      return
    if (res.code !== 200)
      throw new Error('加载个人消息失败')
    const records = res.data?.list || res.data?.records || []
    messages.value = append ? [...messages.value, ...records] : records
    messageTotal.value = Number(res.data?.total) || 0
    messagePage.value = page
  }
  catch (error) {
    if (context === noticeStore.contextVersion && sequence === requestSequence)
      messageError.value = '加载个人消息失败，请重试'
    console.error('加载个人消息失败:', error)
  }
  finally {
    if (context === noticeStore.contextVersion && sequence === requestSequence)
      loading.value = false
  }
}

async function initData() {
  if (!noticeStore.ready)
    return
  const context = noticeStore.contextVersion
  await Promise.all([
    fetchMessages(),
    noticeStore.refresh(),
    fetchUnreadCount().catch(() => {
      if (context === noticeStore.contextVersion)
        messageError.value = '加载消息未读数失败'
    }),
    messageApi.getBizTypeListEnabled().then((res) => {
      if (context === noticeStore.contextVersion && res.code === 200)
        bizTypeOptions.value = res.data || []
    }).catch(error => console.error('加载消息业务类型失败:', error)),
  ])
}

async function loadMore() {
  if (loading.value || noticeStore.loading)
    return
  await Promise.all([
    activeTab.value !== 'notice' && messages.value.length < messageTotal.value ? fetchMessages(true) : null,
    ['all', 'notice'].includes(activeTab.value) && noticeStore.hasMore ? noticeStore.loadMore() : null,
  ])
}

function openPanel() {
  showPanel.value = true
  initData()
}

async function handleMessageClick(msg) {
  if (msg.source === 'notice') {
    await noticeStore.openNotice({ noticeId: msg.id })
    return
  }
  if (isPendingApprovalMessage(msg)) {
    await openApproval(msg)
    return
  }
  if (isApprovalMessage(msg)) {
    showPanel.value = false
    navigateTo(props.doneRoute || '/flow/done')
    return
  }
  await markRead(msg, false)
  showPanel.value = false
  if (props.messageRoute) {
    navigateTo(props.messageRoute, { messageId: msg.id })
    return
  }
  const route = resolveBizRoute(msg)
  if (route) {
    router.push(route)
  }
  else {
    router.push('/message/message-list')
  }
}

async function openApproval(msg) {
  if (!isPendingApprovalMessage(msg)) {
    showPanel.value = false
    navigateTo(props.doneRoute || '/flow/done')
    return
  }
  await markRead(msg, false)
  const taskId = msg.bizKey
  showPanel.value = false
  if (!taskId) {
    navigateTo(props.todoRoute || '/flow/todo')
    return
  }
  navigateTo(props.todoRoute || '/flow/todo', {
    taskId,
    source: 'message',
    t: Date.now(),
  })
}

function navigateTo(target, query = {}) {
  return router.push(mergeMessageNavigationTarget(target, query))
}

function resolveBizRoute(msg) {
  if (msg?.jumpUrl)
    return msg.jumpUrl
  if (msg?.bizType && msg?.bizKey) {
    const bizConfig = bizTypeOptions.value.find(opt => opt.bizType === msg.bizType)
    if (bizConfig?.jumpUrl) {
      return bizConfig.jumpUrl
        .replace(/\$\{bizKey\}/g, msg.bizKey)
        .replace(/\$\{messageId\}/g, msg.id)
    }
  }
  return ''
}

async function markRead(msg, refresh = true) {
  if (!msg?.id || msg.readFlag !== 0)
    return
  const context = noticeStore.contextVersion
  const result = await messageApi.markMessageRead(msg.id)
  if (result.code !== 200 || context !== noticeStore.contextVersion)
    return
  const original = messages.value.find(item => String(item.id) === String(msg.id))
  if (original)
    original.readFlag = 1
  unreadCount.value = Math.max(0, unreadCount.value - 1)
  if (refresh) {
    await fetchUnreadCount()
  }
}

function handleViewAll() {
  showPanel.value = false
  navigateTo(activeTab.value === 'notice' ? '/system/notice-list' : props.messageRoute || '/message/message-list')
}

async function handleMarkAllRead() {
  try {
    await messageApi.markAllMessagesRead()
    window.$message.success('个人消息已标记已读，公告需逐条阅读')
    await initData()
  }
  catch {
    window.$message.error('操作失败')
  }
}

watch(() => noticeStore.contextVersion, () => {
  ++requestSequence
  messages.value = []
  unreadCount.value = 0
  messagePage.value = 0
  messageTotal.value = 0
  bizTypeOptions.value = []
  loading.value = false
  messageError.value = ''
  showPanel.value = false
  initData()
}, { immediate: true })

defineExpose({
  refresh: initData,
})
</script>

<style scoped>
.message-notification-wrapper {
  margin-right: 8px;
  color: var(--chrome-text, var(--text-secondary));
}

.notification-trigger {
  width: 36px;
  height: 36px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: inherit;
  cursor: pointer;
}

.notification-trigger i {
  width: 20px;
  height: 20px;
  font-size: 20px;
  line-height: 1;
}

/* 顶栏自定义配色时 Naive 角标变量可能变浅；强制红底白字保证可读 */
:deep(.n-badge .n-badge-sup) {
  right: 2px !important;
  top: 2px !important;
  z-index: 2;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border: 1px solid color-mix(in srgb, var(--bg-primary, #fff) 70%, transparent);
  border-radius: 999px;
  background: var(--error-color, #e34d59) !important;
  color: #fff !important;
  font-size: 11px;
  font-weight: 700;
  line-height: 16px;
  box-shadow: 0 0 0 1px color-mix(in srgb, var(--error-color, #e34d59) 35%, transparent);
}

:deep(.message-center-drawer.n-drawer),
:deep(.message-center-drawer .n-drawer-content),
:deep(.message-center-drawer .n-drawer-body),
:deep(.message-center-drawer .n-drawer-body-content-wrapper) {
  height: 100%;
  background: transparent !important;
  box-shadow: none;
}

:deep(.message-center-drawer .n-drawer-body-content-wrapper) {
  padding: 0;
}

.message-center {
  height: 100%;
  display: flex;
  flex-direction: column;
  color: var(--text-primary);
  /* 设计图：浅蓝光晕毛玻璃底，不是灰蓝实色 */
  background:
    radial-gradient(90% 55% at 8% 0%, color-mix(in srgb, var(--primary-color) 18%, transparent), transparent 58%),
    radial-gradient(80% 50% at 100% 0%, color-mix(in srgb, var(--primary-color) 22%, transparent), transparent 55%),
    linear-gradient(180deg, color-mix(in srgb, var(--bg-primary, #fff) 82%, #edf3ff) 0%, color-mix(in srgb, var(--bg-secondary, #f5f7fb) 70%, #eaf0fb) 100%);
}

.message-center-header {
  flex: 0 0 auto;
  padding: 20px 20px 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.message-center-title {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.title-icon {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--primary-color);
  background:
    radial-gradient(circle at 50% 40%, color-mix(in srgb, var(--primary-color) 28%, transparent), transparent 70%),
    color-mix(in srgb, var(--primary-color) 10%, var(--bg-primary, #fff));
  box-shadow: 0 0 0 6px color-mix(in srgb, var(--primary-color) 6%, transparent);
}

.title-icon i {
  font-size: 20px;
}

.message-center-header h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0;
}

.icon-button,
.tab-action {
  width: 34px;
  height: 34px;
  border: 1px solid color-mix(in srgb, var(--border-light, #e5e7eb) 70%, transparent);
  background: color-mix(in srgb, var(--bg-primary, #fff) 72%, transparent);
  color: var(--text-secondary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  border-radius: 10px;
  backdrop-filter: blur(10px);
}

.icon-button:hover,
.tab-action:hover {
  background: color-mix(in srgb, var(--bg-primary, #fff) 88%, transparent);
  color: var(--text-primary);
}

.icon-button i,
.tab-action i {
  font-size: 18px;
}

.message-tabs-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 20px 10px;
}

.message-tabs {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 0;
  background: transparent;
}

.message-tab {
  position: relative;
  flex: 0 0 auto;
  min-width: 0;
  height: 34px;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--text-primary);
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease, box-shadow 0.15s ease;
}

.message-tab.active {
  color: #fff;
  background: var(--primary-color);
  box-shadow: 0 6px 14px color-mix(in srgb, var(--primary-color) 28%, transparent);
}

.tab-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 16px;
  height: 16px;
  margin-left: 4px;
  padding: 0 4px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--error-color, #e34d59) 92%, #fff);
  color: #fff;
  font-size: 10px;
  line-height: 1;
  font-weight: 700;
  vertical-align: 1px;
}

.message-tab.active .tab-count {
  background: color-mix(in srgb, #fff 28%, transparent);
}

.message-filter-row {
  display: flex;
  gap: 10px;
  padding: 2px 20px 8px;
}

.message-filter-row :deep(.n-select) {
  flex: 1;
  min-width: 0;
}

.message-filter-row :deep(.n-base-selection) {
  --n-height: 36px !important;
  --n-border-radius: 10px !important;
  background: var(--bg-primary) !important;
  box-shadow: 0 0 0 1px color-mix(in srgb, var(--primary-color) 10%, var(--border-light, #e5e7eb));
}

.notification-hint {
  margin: 0;
  padding: 0 20px 10px;
  font-size: 11px;
  color: var(--text-tertiary);
  line-height: 1.4;
}

.notification-error {
  margin: 0 20px 8px;
}

.message-scrollbar {
  flex: 1;
  min-height: 0;
}

.message-loading {
  min-height: 180px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.message-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 4px 16px 18px;
}

.message-card {
  display: grid;
  grid-template-columns: 40px minmax(0, 1fr);
  gap: 12px;
  padding: 14px 14px 12px;
  border: 1px solid color-mix(in srgb, var(--border-light, #e5e7eb) 80%, transparent);
  border-radius: 12px;
  background: var(--bg-primary);
  box-shadow: 0 1px 2px color-mix(in srgb, #0f172a 4%, transparent);
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease, transform 0.16s ease;
}

.message-card:hover {
  border-color: color-mix(in srgb, var(--primary-color) 28%, var(--border-light, #e5e7eb));
  box-shadow: 0 4px 12px color-mix(in srgb, #0f172a 6%, transparent);
}

.message-card.unread {
  border-color: color-mix(in srgb, var(--primary-color) 22%, var(--border-light, #e5e7eb));
}

.message-icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: color-mix(in srgb, var(--primary-color) 12%, var(--bg-primary, #fff));
  color: var(--primary-color);
}

.message-icon.kind-approval {
  background: color-mix(in srgb, var(--primary-color) 14%, var(--bg-primary, #fff));
  color: var(--primary-color);
}

.message-icon.kind-notice {
  background: color-mix(in srgb, var(--warning-color, #f59e0b) 14%, var(--bg-primary, #fff));
  color: var(--warning-color, #b45309);
}

.message-icon.kind-other {
  background: color-mix(in srgb, var(--info-color, var(--primary-color)) 12%, var(--bg-primary, #fff));
  color: var(--info-color, var(--primary-color));
}

.message-icon i {
  font-size: 20px;
}

.message-content {
  min-width: 0;
}

.message-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 18px;
}

.message-kind-tag {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 600;
  line-height: 20px;
}

.message-kind-tag.kind-approval {
  color: var(--primary-color);
  background: color-mix(in srgb, var(--primary-color) 12%, var(--bg-primary, #fff));
}

.message-kind-tag.kind-notice {
  color: var(--warning-color, #b45309);
  background: color-mix(in srgb, var(--warning-color, #f59e0b) 14%, var(--bg-primary, #fff));
}

.message-kind-tag.kind-other {
  color: var(--info-color, var(--primary-color));
  background: color-mix(in srgb, var(--info-color, var(--primary-color)) 12%, var(--bg-primary, #fff));
}

.message-content h3 {
  margin: 8px 0 6px;
  color: var(--text-primary);
  font-size: 14px;
  line-height: 1.45;
  font-weight: 650;
  letter-spacing: 0;
}

.unread-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  margin-right: 6px;
  border-radius: 50%;
  background: var(--error-color, #e34d59);
  vertical-align: 2px;
}

.message-content p {
  margin: 0;
  color: var(--text-secondary);
  font-size: 13px;
  line-height: 1.55;
  white-space: pre-line;
  word-break: break-word;
}

.approval-meta {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  color: var(--text-tertiary);
  font-size: 12px;
}

.approval-meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.approval-meta-item i {
  flex: 0 0 auto;
  font-size: 14px;
}

.approval-meta-item.read {
  color: #16895a;
}

.approval-meta-item.unread {
  color: var(--primary-color);
}

.message-card-actions {
  margin-top: 10px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.message-center-footer {
  flex: 0 0 auto;
  z-index: 2;
  min-height: 76px;
  box-sizing: border-box;
  padding: 18px 20px 20px;
  border-top: 1px solid color-mix(in srgb, var(--primary-color) 8%, var(--border-light, #e5e7eb));
  /* 与设计图一致：底部独立浅蓝毛玻璃条，和列表白卡区分开 */
  background: color-mix(in srgb, var(--bg-primary, #fff) 62%, color-mix(in srgb, var(--primary-color) 10%, #e8eef8)) !important;
  backdrop-filter: blur(18px) saturate(1.2);
  -webkit-backdrop-filter: blur(18px) saturate(1.2);
  box-shadow: inset 0 1px 0 color-mix(in srgb, var(--bg-primary, #fff) 70%, transparent);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.footer-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  border: 0;
  padding: 0;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  font-size: 13px;
  font-weight: 500;
  line-height: 36px;
  cursor: pointer;
}

.footer-link:hover {
  color: var(--primary-color);
}

.footer-link i {
  font-size: 18px;
}

.message-center-footer :deep(.n-button) {
  --n-height: 36px !important;
  --n-border-radius: 12px !important;
  --n-padding: 0 18px !important;
  height: 36px;
  padding: 0 18px;
  border-radius: 12px !important;
  font-weight: 600;
}

.message-empty {
  margin-top: 80px;
}

.load-more {
  padding: 4px 14px 8px;
  text-align: center;
}

.load-more-text {
  display: inline-block;
  color: var(--text-tertiary);
  border: 0;
  background: transparent;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
  transition: color 0.16s ease;
}

.load-more-text:hover {
  color: var(--primary-color);
}

.message-center button:focus-visible,
.message-card:focus-visible {
  outline: 2px solid var(--primary-color);
  outline-offset: 1px;
}

@media (max-width: 520px) {
  .message-center-header,
  .message-tabs-row,
  .message-filter-row,
  .notification-hint,
  .message-center-footer {
    padding-left: 14px;
    padding-right: 14px;
  }

  .message-list {
    padding-left: 10px;
    padding-right: 10px;
  }
}
</style>

<!-- Drawer teleport 到 body，补一层全局兜底，避免底栏样式偶发未命中 -->
<style>
.message-center-drawer .message-center-footer {
  min-height: 76px !important;
  padding: 18px 20px 20px !important;
  border-top: 1px solid color-mix(in srgb, var(--primary-color) 8%, var(--border-light, #e5e7eb)) !important;
  background: color-mix(in srgb, var(--bg-primary, #fff) 62%, color-mix(in srgb, var(--primary-color) 10%, #e8eef8)) !important;
  backdrop-filter: blur(18px) saturate(1.2);
  -webkit-backdrop-filter: blur(18px) saturate(1.2);
}

.message-center-drawer .message-center-footer .n-button {
  height: 36px !important;
  border-radius: 12px !important;
}
</style>

<!-- Drawer teleport 到 body，补一层全局兜底，避免底栏样式偶发未命中 -->
<style>
.message-center-drawer .message-center-footer {
  min-height: 76px !important;
  padding: 18px 20px 20px !important;
  border-top: 1px solid color-mix(in srgb, var(--primary-color) 8%, var(--border-light, #e5e7eb)) !important;
  background: color-mix(in srgb, var(--bg-primary, #fff) 62%, color-mix(in srgb, var(--primary-color) 10%, #e8eef8)) !important;
  backdrop-filter: blur(18px) saturate(1.2);
  -webkit-backdrop-filter: blur(18px) saturate(1.2);
}

.message-center-drawer .message-center-footer .n-button {
  height: 36px !important;
  border-radius: 12px !important;
}
</style>
