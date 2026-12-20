<template>
  <nav class="forge-side-menu" :class="{ 'forge-side-menu--collapsed': collapsed }" aria-label="主导航">
    <div
      ref="scroll" class="forge-side-menu__scroll"
      @wheel.passive="cancelReveal" @pointerdown="cancelReveal"
    >
      <SideMenuNode v-for="item in menuOptions" :key="item.key" :item="item" :level="0" />
    </div>
  </nav>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, provide, shallowRef, useTemplateRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useMenu } from '@/composables'
import { useAppStore } from '@/store'
import { useWorkspaceBadgeStore } from '@/stores/flow/workspaceBadgeStore'
import { useNavigationMenuStore } from '@/stores/layout/navigationMenuStore'
import { useNavigationWidthsStore } from '@/stores/layout/navigationWidths'
import { findMenuTrail, menuKeyText, sideMenuContext } from '../navigation-menu'
import { useSideMenuPosition } from './composables/useSideMenuPosition'
import SideMenuNode from './SideMenuNode.vue'

const props = defineProps({
  options: Array,
  collapsedOverride: { type: Boolean, default: undefined },
  expandAll: Boolean,
  scope: { type: String, default: 'sidebar' },
})
const emit = defineEmits(['select'])
const route = useRoute()
const appStore = useAppStore()
const widths = useNavigationWidthsStore()
const expansion = useNavigationMenuStore()
const badges = useWorkspaceBadgeStore()
const { processedMenus, activeKey, handleMenuSelect } = useMenu()

const scroll = useTemplateRef('scroll')
const searchChoices = shallowRef(new Map())
const collapsed = computed(() => props.collapsedOverride ?? appStore.collapsed)
const baseMenus = computed(() => props.options ?? processedMenus.value)
const menuOptions = computed(() => badges.attachBadges(baseMenus.value))
const trail = computed(() => findMenuTrail(baseMenus.value, activeKey.value))
const trailKeys = computed(() => trail.value.map(item => menuKeyText(item.key)))
const ancestorKeys = computed(() => new Set(trailKeys.value.slice(0, -1)))
const currentKey = computed(() => {
  if (collapsed.value)
    return trailKeys.value[0]
  return trailKeys.value.find(key => ancestorKeys.value.has(key) && !isExpanded(key)) ?? trailKeys.value.at(-1)
})
const { reveal, cancelReveal } = useSideMenuPosition({
  scroll,
  currentKey,
  collapsed,
  routePath: () => route.fullPath,
  isResizing: () => Boolean(widths.preview),
})

function isExpanded(key) {
  if (props.expandAll)
    return searchChoices.value.get(key) ?? true
  return expansion.groupChoice(props.scope, key) ?? ancestorKeys.value.has(key)
}

async function toggleGroup(item, node) {
  const key = menuKeyText(item.key)
  const open = !isExpanded(key)
  if (props.expandAll)
    searchChoices.value = new Map(searchChoices.value).set(key, open)
  else
    expansion.setGroupChoice(props.scope, key, open)

  if (open && !ancestorKeys.value.has(key)) {
    await nextTick()
    reveal(() => [...node.querySelectorAll(':scope > .forge-side-menu-children > div > div > .forge-side-menu-item')]
      .slice(0, 4), true)
  }
}

function select(item) {
  handleMenuSelect(item.key, item.path)
  emit('select', item)
}

provide(sideMenuContext, { collapsed, trailKeys, currentKey, isExpanded, toggleGroup, select })

watch(baseMenus, () => {
  searchChoices.value = new Map()
})
watch(() => route.fullPath, (path, previousPath) => {
  // 只有已完成的路由变化才自动打开当前路径。角标更新不会改动展开选择。
  if (path !== previousPath) {
    for (const key of ancestorKeys.value)
      expansion.setGroupChoice(props.scope, key, true)
  }
})
watch(() => route.path, (path, previousPath) => {
  const taskPage = /^\/(?:flow|workspace)\/(?:todo|done|started|cc)/
  if (taskPage.test(path) || taskPage.test(previousPath))
    badges.refresh()
})

let unsubscribe
onMounted(() => {
  unsubscribe = badges.subscribe()
})
onBeforeUnmount(() => unsubscribe?.())
</script>

<style src="./side-menu.css"></style>
