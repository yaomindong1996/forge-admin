<template>
  <SidebarNavigation collapsible>
    <template #tools>
      <MessageNotification />
      <CompactLayoutTools />
    </template>
  </SidebarNavigation>
</template>

<script setup>
import CompactLayoutTools from '@/layouts/components/CompactLayoutTools.vue'
import MessageNotification from '@/layouts/components/MessageNotification.vue'
import SidebarNavigation from '@/layouts/components/SidebarNavigation.vue'
</script>
