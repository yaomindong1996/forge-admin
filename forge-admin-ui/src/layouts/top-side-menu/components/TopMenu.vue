<template>
  <TopMenuBar class="top-menu" :items="topMenuOptions" :active-key="activeKey" @select="handleMenuSelect" />
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { findFirstMenuWithPath, useMenu } from '@/composables'
import TopMenuBar from '@/layouts/components/TopMenuBar.vue'
import { useWorkspaceBadgeStore } from '@/stores/flow/workspaceBadgeStore'

const { processedMenus, activeKey, handleMenuSelect: navigate } = useMenu()
const badges = useWorkspaceBadgeStore()
const topMenuOptions = computed(() => badges.attachBadges(processedMenus.value))
let unsubscribe
onMounted(() => {
  unsubscribe = badges.subscribe()
})
onBeforeUnmount(() => unsubscribe?.())

function handleMenuSelect(item) {
  const target = item.children?.length ? findFirstMenuWithPath(item) : item
  if (target)
    navigate(target.key, target.path)
}
</script>
