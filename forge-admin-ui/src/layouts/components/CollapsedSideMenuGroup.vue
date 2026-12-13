<template>
  <NPopover
    v-model:show="open" trigger="click" placement="right-start" :show-arrow="false"
    content-class="forge-side-menu-popover-content"
  >
    <template #trigger>
      <button
        ref="trigger" class="forge-side-menu-item" type="button"
        :title="title" :aria-label="title" aria-haspopup="menu" :aria-expanded="open"
        :aria-current="current ? 'true' : undefined" :data-menu-current="current || undefined"
        @keydown.down.prevent.stop="openMenu" @keydown.esc="handleEscape"
      >
        <span v-if="current" class="forge-side-menu-selection" aria-hidden="true" />
        <span class="forge-side-menu-icon">
          <component :is="item.icon" v-if="item.icon" />
          <i v-else class="i-lucide:folder" aria-hidden="true" />
          <span
            v-if="item.badgeText" class="forge-side-menu-badge is-corner"
            :class="`tone-${item.badgeTone || 'muted'}`"
          >{{ item.badgeText }}</span>
        </span>
      </button>
    </template>

    <div
      ref="menu" class="forge-side-menu-flyout" role="menu" :aria-label="item.label"
      @keydown.down.prevent="moveFocus(1)" @keydown.up.prevent="moveFocus(-1)"
      @keydown.esc="handleEscape"
    >
      <button
        v-for="child in entries" :key="child.key" class="forge-side-menu-flyout-item"
        :aria-current="menuKeyText(child.key) === activeKey ? 'page' : undefined"
        :title="child.flyoutLabel" type="button" role="menuitem" tabindex="-1"
        @click="select(child)"
      >
        <span v-if="child.icon" class="forge-side-menu-flyout-icon">
          <component :is="child.icon" />
        </span>
        <span class="forge-side-menu-label">{{ child.flyoutLabel }}</span>
        <span
          v-if="child.badgeText" class="forge-side-menu-badge"
          :class="`tone-${child.badgeTone || 'muted'}`"
        >{{ child.badgeText }}</span>
      </button>
    </div>
  </NPopover>
</template>

<script setup>
import { NPopover } from 'naive-ui'
import { computed, nextTick, ref, useTemplateRef, watch } from 'vue'
import { menuKeyText } from '../navigation-menu'

const props = defineProps({
  item: { type: Object, required: true },
  activeKey: String,
  current: Boolean,
})
const emit = defineEmits(['select'])
const open = ref(false)
const menu = useTemplateRef('menu')
const trigger = useTemplateRef('trigger')
const title = computed(() => props.item.badgeText ? `${props.item.label}（${props.item.badgeText}）` : props.item.label)

function collectEntries(items, parents = []) {
  return items.flatMap((item) => {
    const labels = [...parents, item.label]
    const entry = { ...item, flyoutLabel: labels.join(' / ') }
    if (!item.children?.length)
      return [entry]
    const children = collectEntries(item.children, labels)
    return item.path ? [entry, ...children] : children
  })
}

const entries = computed(() => collectEntries(props.item.children))
const buttons = () => [...(menu.value?.querySelectorAll('button') || [])]

watch(open, async (visible) => {
  if (visible) {
    await nextTick()
    buttons()[0]?.focus()
  }
})

function openMenu() {
  if (open.value)
    buttons()[0]?.focus()
  else
    open.value = true
}

function moveFocus(step) {
  const items = buttons()
  const index = items.indexOf(document.activeElement)
  items[(index + step + items.length) % items.length]?.focus()
}

function closeAndFocus() {
  open.value = false
  trigger.value?.focus({ preventScroll: true })
}

function handleEscape(event) {
  if (!open.value)
    return
  event.stopPropagation()
  event.preventDefault()
  closeAndFocus()
}

function select(item) {
  closeAndFocus()
  emit('select', item)
}
</script>
