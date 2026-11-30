<template>
  <DictDataPanel
    :dict-type="dictType"
    :dict-name="dictName"
    show-back
    @close="handleBack"
  />
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import DictDataPanel from './components/DictDataPanel.vue'

defineOptions({ name: 'DictData', title: '字典数据' })

const route = useRoute()
const router = useRouter()

const dictType = computed(() => (route.query.dictType ? String(route.query.dictType) : ''))
const dictName = computed(() => (route.query.dictName ? String(route.query.dictName) : ''))

function handleBack() {
  router.push('/system/dictType')
}
</script>
