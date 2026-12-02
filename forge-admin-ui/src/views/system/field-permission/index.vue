<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()

onMounted(() => {
  router.replace({ path: '/system/dataScopeConfig', query: { tab: 'field' } })
})
</script>

<template>
  <div class="field-permission-redirect">
    正在跳转到数据权限配置…
  </div>
</template>

<style scoped>
.field-permission-redirect {
  padding: 24px;
  color: var(--text-tertiary);
  font-size: 13px;
}
</style>
