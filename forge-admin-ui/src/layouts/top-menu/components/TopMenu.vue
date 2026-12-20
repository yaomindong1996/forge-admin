<template>
  <TopMenuBar class="top-menu" :items="menuOptions" :active-key="activeKey" dropdown @select="handleMenuSelect" />
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { useMenu } from '@/composables'
import TopMenuBar from '@/layouts/components/TopMenuBar.vue'
import { useWorkspaceBadgeStore } from '@/stores/flow/workspaceBadgeStore'

const { processedMenus, activeKey, handleMenuSelect: navigate } = useMenu()
const badges = useWorkspaceBadgeStore()
const menuOptions = computed(() => badges.attachBadges(processedMenus.value))
let unsubscribe
onMounted(() => {
  unsubscribe = badges.subscribe()
})
onBeforeUnmount(() => unsubscribe?.())

function handleMenuSelect(item) {
  navigate(item.key, item.path)
}
</script>
