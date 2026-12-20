<template>
  <div
    class="forge-side-menu-node"
    :class="{ 'is-active': isCurrent, 'is-trail': isOnTrail, 'is-expanded': isExpanded }"
    :style="{ '--menu-level': level }"
  >
    <!-- 折叠目录使用可键盘访问的浮层，展开目录在原位开合 -->
    <CollapsedSideMenuGroup
      v-if="hasChildren && collapsed" :item="item" :current="isCurrent"
      :active-key="trailKeys.at(-1)" @select="select"
    />
    <button
      v-else class="forge-side-menu-item" type="button" :title="accessibleTitle"
      :aria-label="collapsed ? accessibleTitle : undefined"
      :aria-current="isCurrent ? (hasChildren ? 'true' : 'page') : undefined"
      :aria-expanded="hasChildren ? isExpanded : undefined" :data-menu-current="isCurrent || undefined"
      @click="handleClick"
    >
      <span v-if="isCurrent" class="forge-side-menu-selection" aria-hidden="true" />
      <span class="forge-side-menu-icon">
        <component :is="item.icon" v-if="item.icon" />
        <i v-else :class="hasChildren ? 'i-lucide:folder' : 'i-lucide:file-text'" aria-hidden="true" />
        <span v-if="collapsed && item.badgeText" class="forge-side-menu-badge is-corner" :class="badgeClass">
          {{ item.badgeText }}
        </span>
      </span>
      <template v-if="!collapsed">
        <span class="forge-side-menu-label">{{ item.label }}</span>
        <span v-if="item.badgeText" class="forge-side-menu-badge" :class="badgeClass">{{ item.badgeText }}</span>
        <span v-if="hasChildren || !item.badgeText" class="forge-side-menu-arrow" aria-hidden="true">
          <i :class="hasChildren ? 'i-lucide:chevron-down' : 'i-lucide:arrow-up-right'" />
        </span>
      </template>
    </button>

    <!-- inert 立即移除折叠内容的焦点，网格过渡负责显示效果 -->
    <div
      v-if="hasChildren && !collapsed" class="forge-side-menu-children"
      :class="{ 'is-expanded': isExpanded }" :inert="!isExpanded"
    >
      <div class="forge-side-menu-branch">
        <SideMenuNode
          v-for="child in mountedChildren ? item.children : []" :key="child.key" :item="child" :level="level + 1"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, inject, ref, watch } from 'vue'
import { menuKeyText, sideMenuContext } from '../navigation-menu'
import CollapsedSideMenuGroup from './CollapsedSideMenuGroup.vue'

const props = defineProps({
  item: { type: Object, required: true },
  level: { type: Number, required: true },
})
const { collapsed, currentKey, trailKeys, isExpanded: groupExpanded, toggleGroup, select } = inject(sideMenuContext)
const key = computed(() => menuKeyText(props.item.key))
const hasChildren = computed(() => Boolean(props.item.children?.length))
const isExpanded = computed(() => hasChildren.value && groupExpanded(key.value))
const isCurrent = computed(() => currentKey.value === key.value)
const isOnTrail = computed(() => trailKeys.value.includes(key.value))
const accessibleTitle = computed(() => props.item.badgeText
  ? `${props.item.label}（${props.item.badgeText}）`
  : props.item.label)
const badgeClass = computed(() => `tone-${props.item.badgeTone || 'muted'}`)
const mountedChildren = ref(false)

watch([isExpanded, collapsed], ([open, iconOnly]) => {
  if (open && !iconOnly)
    mountedChildren.value = true
}, { immediate: true })

function handleClick(event) {
  if (hasChildren.value)
    toggleGroup(props.item, event.currentTarget.parentElement)
  else
    select(props.item)
}
</script>
