<template>
  <div class="sidebar-brand" :class="{ 'is-collapsed': appStore.collapsed }">
    <TheLogo surface="sidebar" />
    <TheTitle v-if="!appStore.collapsed" />
  </div>
</template>

<script setup>
import TheLogo from '@/components/common/TheLogo.vue'
import TheTitle from '@/components/common/TheTitle.vue'
import { useAppStore } from '@/store'

const appStore = useAppStore()
</script>

<style scoped>
.sidebar-brand {
  --brand-title-text-color: var(--side-menu-text-color);
  height: 48px;
  padding-inline: 16px 8px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.sidebar-brand.is-collapsed {
  justify-content: center;
  padding-inline: 0;
}

.sidebar-brand :deep(.the-title) {
  font-size: 14px;
}
</style>
