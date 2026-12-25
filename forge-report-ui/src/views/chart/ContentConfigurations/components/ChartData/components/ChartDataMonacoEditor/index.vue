<template>
  <n-alert type="warning" :show-icon="true" style="margin-bottom: 12px">
    JS 过滤器已禁用，不会执行，也不会把原始数据当作过滤结果。旧配置仅可查看或删除。
  </n-alert>

  <template v-if="targetData.filter">
    <n-card>
      <p><span class="func-keyword">function</span>&nbsp;&nbsp;filter(data, res)&nbsp;&nbsp;{</p>
      <div class="go-ml-4">
        <n-code :code="targetData.filter" language="typescript"></n-code>
      </div>
      <p>}</p>
      <template #footer>
        <n-space justify="end">
          <n-button tertiary size="small" @click="viewFilter">查看</n-button>
          <n-button tertiary size="small" @click="delFilter">删除</n-button>
        </n-space>
      </template>
    </n-card>
  </template>
  <template v-else>
    <n-text depth="3">当前组件没有已保存的过滤器。</n-text>
  </template>

  <n-modal class="go-chart-data-monaco-editor" v-model:show="showModal" :mask-closable="false" :closeOnEsc="false">
    <n-card :bordered="false" role="dialog" size="small" aria-modal="true" style="width: 720px">
      <template #header>
        <n-text>查看已保存的过滤器（已禁用）</n-text>
      </template>
      <n-space size="small" vertical>
        <n-tag type="warning">该过滤器不会执行</n-tag>
        <n-tag type="info">
          <span class="func-keyword">function</span>&nbsp;&nbsp;filter(data, res)&nbsp;&nbsp;{
        </n-tag>
        <n-code :code="targetData.filter || ''" language="javascript"></n-code>
        <n-tag type="info">}</n-tag>
      </n-space>
      <template #action>
        <n-space justify="end">
          <n-button size="medium" @click="closeFilter">关闭</n-button>
          <n-button size="medium" @click="delFilter">删除</n-button>
        </n-space>
      </template>
    </n-card>
  </n-modal>
</template>

<script lang="ts" setup>
import { ref } from 'vue'
import { useTargetData } from '../../../hooks/useTargetData.hook'
import { goDialog } from '@/utils'

const { targetData } = useTargetData()
const showModal = ref(false)

const viewFilter = () => {
  showModal.value = true
}

const delFilter = () => {
  goDialog({
    message: '是否删除过滤器',
    onPositiveCallback: () => {
      targetData.value.filter = undefined
      showModal.value = false
    }
  })
}

const closeFilter = () => {
  showModal.value = false
}
</script>

<style lang="scss" scoped>
.func-keyword {
  color: #b478cf;
}
@include go('chart-data-monaco-editor') {
  &.n-card.n-modal,
  .n-card {
    @extend .go-background-filter;
  }
}
</style>
