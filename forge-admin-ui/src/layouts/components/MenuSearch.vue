<template>
  <div class="menu-search-wrapper">
    <n-tooltip placement="bottom" trigger="hover">
      <template #trigger>
        <button class="search-trigger" type="button" title="搜索全部菜单 (Ctrl + K)" aria-label="搜索全部菜单" @click="handleOpen">
          <i class="i-lucide:search" aria-hidden="true" />
        </button>
      </template>
      <span>搜索菜单 (Ctrl + K)</span>
    </n-tooltip>

    <n-modal
      v-model:show="showModal"
      :show-icon="false"
      :mask-closable="true"
      preset="card"
      class="menu-search-modal"
      :bordered="false"
      :closable="false"
      :style="modalStyle"
      @after-enter="focusInput"
    >
      <div class="search-container" @keydown.esc.stop="handleClose">
        <div class="search-input-wrapper" :class="{ focused: inputFocused }">
          <i class="search-icon i-lucide:search" aria-hidden="true" />
          <input
            ref="inputRef"
            v-model="searchKeyword"
            type="text"
            class="search-input"
            placeholder="搜索菜单名称、路径..."
            autocomplete="off"
            @focus="inputFocused = true"
            @blur="inputFocused = false"
            @keydown.up.prevent="handleKeyUp"
            @keydown.down.prevent="handleKeyDown"
            @keydown.enter.prevent="handleEnter"
            @keydown.esc.prevent="handleClose"
          >
          <kbd class="esc-hint">ESC</kbd>
        </div>

        <div v-if="filteredMenus.length > 0" class="search-results">
          <div class="section-header">
            <i class="i-lucide:list-filter" aria-hidden="true" />
            <span>搜索结果</span>
            <span class="section-count">{{ filteredMenus.length }}</span>
            <span class="section-line" aria-hidden="true" />
          </div>
          <div ref="listRef" class="results-list" role="listbox">
            <button
              v-for="(item, index) in filteredMenus"
              :key="item.path"
              type="button"
              class="result-item"
              role="option"
              :aria-selected="selectedIndex === index"
              :class="{ active: selectedIndex === index }"
              @click="handleSelect(item)"
              @mouseenter="selectedIndex = index"
            >
              <div class="item-icon" :class="toneClass(index)">
                <IconRenderer
                  v-if="getMenuIcon(item)"
                  :icon="getMenuIcon(item)"
                  :font-size="16"
                  custom-style="color: currentColor"
                />
                <i v-else class="i-lucide:file-text" />
              </div>
              <div class="item-content">
                <div class="item-title" v-html="highlightText(item.title)" />
                <div class="item-path">
                  {{ item.path }}
                </div>
              </div>
              <i class="item-enter i-lucide:corner-down-left" aria-hidden="true" />
            </button>
          </div>
        </div>

        <div v-else-if="searchKeyword" class="search-empty">
          <i class="empty-icon i-lucide:search-x" aria-hidden="true" />
          <p class="empty-text">
            未找到匹配的菜单
          </p>
          <p class="empty-hint">
            请尝试其他关键词
          </p>
        </div>

        <div v-else class="recent-visits">
          <div class="section-header">
            <i class="i-lucide:history" aria-hidden="true" />
            <span>最近访问</span>
            <span class="section-line" aria-hidden="true" />
          </div>
          <div v-if="recentMenus.length" class="recent-list" role="listbox">
            <button
              v-for="(item, index) in recentMenus"
              :key="item.path"
              type="button"
              class="recent-item"
              role="option"
              :aria-selected="selectedIndex === index"
              :class="{ active: selectedIndex === index }"
              @click="handleSelect(item)"
              @mouseenter="selectedIndex = index"
            >
              <div class="item-icon" :class="toneClass(index)">
                <IconRenderer
                  v-if="getMenuIcon(item)"
                  :icon="getMenuIcon(item)"
                  :font-size="16"
                  custom-style="color: currentColor"
                />
                <i v-else class="i-lucide:file-text" />
              </div>
              <span class="recent-title">{{ item.title }}</span>
            </button>
          </div>
          <p v-else class="recent-empty">
            暂无最近访问，搜索菜单后会自动记录
          </p>
        </div>

        <div class="search-footer">
          <div class="footer-item">
            <kbd class="key"><i class="i-lucide:arrow-up" /></kbd>
            <kbd class="key"><i class="i-lucide:arrow-down" /></kbd>
            <span>选择</span>
          </div>
          <div class="footer-item">
            <kbd class="key">↵</kbd>
            <span>确认</span>
          </div>
          <div class="footer-item">
            <kbd class="key">esc</kbd>
            <span>关闭</span>
          </div>
        </div>
      </div>
    </n-modal>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import IconRenderer from '@/components/IconRenderer.vue'
import { useMenu } from '@/composables'
import { usePermissionStore } from '@/store'
import { escapeHtml } from '@/utils/sanitize-html'

const permissionStore = usePermissionStore()
const { handleMenuSelect: baseHandleMenuSelect } = useMenu()

const showModal = ref(false)
const searchKeyword = ref('')
const selectedIndex = ref(0)
const inputRef = ref(null)
const listRef = ref(null)
const recentMenus = ref([])
const inputFocused = ref(false)

const modalStyle = {
  width: 'min(640px, calc(100vw - 32px))',
  padding: 0,
  borderRadius: '16px',
  overflow: 'hidden',
}

const flatMenus = computed(() => {
  const menus = permissionStore.menus || []
  const result = []

  const flatten = (items, parentName = '') => {
    if (!Array.isArray(items))
      return
    items.forEach((item) => {
      const menuName = item.name || item.label || item.title || item.meta?.title || ''
      const menuPath = item.path || ''
      if (menuPath && menuPath !== '/') {
        result.push({
          ...item,
          title: menuName,
          path: menuPath,
          icon: getMenuIcon(item),
          fullTitle: parentName ? `${parentName} / ${menuName}` : menuName,
        })
      }
      if (item.children && item.children.length > 0)
        flatten(item.children, menuName)
    })
  }

  flatten(menus)
  return result
})

const filteredMenus = computed(() => {
  if (!searchKeyword.value.trim())
    return []
  const keyword = searchKeyword.value.toLowerCase().trim()
  return flatMenus.value.filter((item) => {
    return item.title?.toLowerCase().includes(keyword) || item.path?.toLowerCase().includes(keyword)
  })
})

const activeList = computed(() => {
  if (searchKeyword.value.trim())
    return filteredMenus.value
  return recentMenus.value
})

function toneClass(index) {
  return `tone-${index % 3}`
}

function highlightText(text) {
  const escaped = escapeHtml(text)
  const keyword = searchKeyword.value.trim()
  if (!keyword || !escaped)
    return escaped
  const regex = new RegExp(`(${keyword.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')})`, 'gi')
  return escaped.replace(regex, '<mark>$1</mark>')
}

function getMenuIcon(item) {
  return item?.icon || item?.meta?.icon || item?.menuIcon || item?.resourceIcon || ''
}

function focusInput() {
  nextTick(() => inputRef.value?.focus())
}

function handleOpen() {
  showModal.value = true
  searchKeyword.value = ''
  selectedIndex.value = 0
  loadRecentMenus()
  focusInput()
}

function handleClose() {
  showModal.value = false
  inputFocused.value = false
}

function handleSelect(item) {
  if (!item || !item.path)
    return
  saveRecentMenu(item)
  baseHandleMenuSelect(item.key || item.id, item.path)
  handleClose()
}

function handleKeyUp() {
  const list = activeList.value
  if (!list.length)
    return
  selectedIndex.value = (selectedIndex.value - 1 + list.length) % list.length
  scrollToSelected()
}

function handleKeyDown() {
  const list = activeList.value
  if (!list.length)
    return
  selectedIndex.value = (selectedIndex.value + 1) % list.length
  scrollToSelected()
}

function handleEnter() {
  const list = activeList.value
  if (list.length > 0 && selectedIndex.value >= 0)
    handleSelect(list[selectedIndex.value])
}

function scrollToSelected() {
  nextTick(() => {
    const list = listRef.value
    if (!list)
      return
    const selectedItem = list.children[selectedIndex.value]
    selectedItem?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  })
}

function loadRecentMenus() {
  try {
    const stored = localStorage.getItem('recentMenus')
    if (stored) {
      const recent = JSON.parse(stored)
      recentMenus.value = (Array.isArray(recent) ? recent : [])
        .slice(0, 6)
        .map((item) => {
          const matched = flatMenus.value.find(menu => menu.path === item.path)
          return {
            ...item,
            icon: getMenuIcon(item) || getMenuIcon(matched),
          }
        })
    }
    else {
      recentMenus.value = []
    }
  }
  catch (e) {
    console.error('加载最近访问失败:', e)
    recentMenus.value = []
  }
}

function saveRecentMenu(item) {
  try {
    const stored = localStorage.getItem('recentMenus')
    let recent = stored ? JSON.parse(stored) : []
    recent = recent.filter(m => m.path !== item.path)
    recent.unshift({
      path: item.path,
      title: item.title,
      icon: getMenuIcon(item),
    })
    recent = recent.slice(0, 10)
    localStorage.setItem('recentMenus', JSON.stringify(recent))
  }
  catch (e) {
    console.error('保存最近访问失败:', e)
  }
}

watch(filteredMenus, () => {
  selectedIndex.value = 0
})

watch(searchKeyword, () => {
  selectedIndex.value = 0
})

function handleKeydown(e) {
  if ((e.ctrlKey || e.metaKey) && e.key === 'k') {
    e.preventDefault()
    if (!showModal.value)
      handleOpen()
  }
}

onMounted(() => {
  document.addEventListener('keydown', handleKeydown)
  loadRecentMenus()
})

onUnmounted(() => {
  document.removeEventListener('keydown', handleKeydown)
})
</script>

<style scoped>
.menu-search-wrapper {
  display: flex;
  align-items: center;
}

.search-trigger {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--chrome-text, var(--text-secondary));
  cursor: pointer;
  transition: color 0.15s ease, background-color 0.15s ease;
}

.search-trigger:hover {
  color: var(--chrome-text, var(--text-primary));
  background: color-mix(in srgb, var(--text-primary) 6%, transparent);
}

.search-trigger i {
  width: 16px;
  height: 16px;
  font-size: 16px;
  line-height: 1;
}

:deep(.menu-search-modal.n-card) {
  border: 0;
  border-radius: 16px;
  background: var(--bg-primary, #fff);
  box-shadow:
    0 24px 48px color-mix(in srgb, #0f172a 16%, transparent),
    0 2px 8px color-mix(in srgb, #0f172a 6%, transparent);
}

:deep(.menu-search-modal .n-card-header),
:deep(.menu-search-modal .n-card__footer) {
  display: none;
}

:deep(.menu-search-modal .n-card__content) {
  padding: 0 !important;
}

.search-container {
  display: flex;
  flex-direction: column;
  min-height: 280px;
  max-height: min(560px, calc(100vh - 96px));
}

.search-input-wrapper {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 18px 20px 8px;
  padding: 0 12px;
  height: 48px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 10px;
  background: var(--bg-secondary, #f6f8fb);
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease,
    box-shadow 0.15s ease;
}

.search-input-wrapper.focused {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 55%, transparent);
  background: color-mix(in srgb, var(--primary-color, #356de0) 6%, #fff);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--primary-color, #356de0) 12%, transparent);
}

.search-icon {
  flex: none;
  width: 18px;
  height: 18px;
  font-size: 18px;
  color: var(--text-tertiary, #94a3b8);
}

.search-input-wrapper.focused .search-icon {
  color: var(--primary-color, #356de0);
}

.search-input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--text-primary, #0f172a);
  font: inherit;
  font-size: 15px;
}

.search-input::placeholder {
  color: var(--text-tertiary, #94a3b8);
}

.esc-hint,
.key {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  min-width: 28px;
  height: 22px;
  padding: 0 7px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 6px;
  background: var(--bg-primary, #fff);
  color: var(--text-tertiary, #94a3b8);
  font-family: inherit;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}

.section-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 8px 20px 12px;
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  font-weight: 600;
}

.section-header i {
  width: 15px;
  height: 15px;
  color: var(--text-secondary, #64748b);
}

.section-count {
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
  font-weight: 500;
}

.section-line {
  flex: 1;
  height: 1px;
  background: var(--border-light, #eef2f6);
}

.search-results {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.results-list {
  flex: 1;
  max-height: 320px;
  margin: 0 12px;
  padding: 0 0 4px;
  overflow: auto;
  scrollbar-width: thin;
  scrollbar-color: color-mix(in srgb, var(--text-tertiary) 40%, transparent) transparent;
}

.result-item,
.recent-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  margin: 0;
  border: 1px solid transparent;
  background: transparent;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease;
}

.result-item {
  padding: 10px 12px;
  border-radius: 10px;
}

.result-item:hover,
.result-item.active {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 28%, transparent);
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, #fff);
}

.item-icon {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 8px;
  font-size: 16px;
}

.item-icon.tone-0 {
  background: #eff6ff;
  color: #2563eb;
}

.item-icon.tone-1 {
  background: #f5f3ff;
  color: #7c3aed;
}

.item-icon.tone-2 {
  background: #ecfdf5;
  color: #059669;
}

.item-content {
  flex: 1;
  min-width: 0;
}

.item-title {
  margin-bottom: 2px;
  color: var(--text-primary, #0f172a);
  font-size: 14px;
  font-weight: 500;
  line-height: 1.35;
}

.item-title :deep(mark) {
  padding: 0 2px;
  border-radius: 2px;
  background: color-mix(in srgb, var(--primary-color, #356de0) 16%, transparent);
  color: var(--primary-color, #356de0);
}

.item-path {
  overflow: hidden;
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-enter {
  flex: none;
  width: 14px;
  height: 14px;
  color: var(--text-tertiary, #94a3b8);
  opacity: 0;
  transition: opacity 0.15s ease;
}

.result-item:hover .item-enter,
.result-item.active .item-enter {
  opacity: 1;
  color: var(--primary-color, #356de0);
}

.search-empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px 20px;
  text-align: center;
}

.empty-icon {
  width: 36px;
  height: 36px;
  margin-bottom: 12px;
  color: var(--text-tertiary, #94a3b8);
  font-size: 36px;
}

.empty-text {
  margin: 0 0 6px;
  color: var(--text-primary, #0f172a);
  font-size: 15px;
  font-weight: 500;
}

.empty-hint {
  margin: 0;
  color: var(--text-tertiary, #94a3b8);
  font-size: 13px;
}

.recent-visits {
  flex: 1;
  min-height: 0;
  padding-bottom: 4px;
}

.recent-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding: 0 20px 8px;
}

.recent-item {
  width: auto;
  max-width: 100%;
  min-height: 44px;
  padding: 8px 12px 8px 8px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 10px;
  background: var(--bg-primary, #fff);
}

.recent-item:hover,
.recent-item.active {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 40%, transparent);
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, #fff);
}

.recent-title {
  overflow: hidden;
  max-width: 148px;
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  font-weight: 500;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-empty {
  margin: 8px 20px 16px;
  color: var(--text-tertiary, #94a3b8);
  font-size: 13px;
}

.search-footer {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  align-items: center;
  justify-content: flex-end;
  margin-top: auto;
  padding: 12px 20px 16px;
  border-top: 1px solid var(--border-light, #eef2f6);
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
}

.footer-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.key i {
  width: 12px;
  height: 12px;
}

.results-list::-webkit-scrollbar {
  width: 6px;
}

.results-list::-webkit-scrollbar-thumb {
  border-radius: 999px;
  background: color-mix(in srgb, var(--text-tertiary) 40%, transparent);
}
</style>
