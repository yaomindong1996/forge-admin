<template>
  <div>
    <!-- 空白布局也保留恢复入口；工作台在顶栏调用同一个 Pinia 状态 -->
    <n-tooltip v-if="showTrigger" trigger="hover" placement="left">
      <template #trigger>
        <button
          id="layout-setting"
          class="layout-setting-entry"
          type="button"
          aria-label="布局与外观"
          @click="appStore.appearanceOpen = true"
        >
          <i class="i-lucide:panels-top-left" />
        </button>
      </template>
      布局与外观
    </n-tooltip>
    <n-drawer
      v-model:show="appStore.appearanceOpen"
      placement="right"
      width="min(760px, calc(100vw - 24px))"
      class="appearance-drawer"
      to="body"
    >
      <n-drawer-content title="布局与外观" closable :native-scrollbar="false">
        <!-- 统一设置，无论切到哪种布局面板都不会销毁 -->
        <n-tabs v-model:value="activeTab" type="line" class="appearance-tabs">
          <n-tab-pane name="layout" tab="布局" display-directive="show">
            <LayoutPicker v-model="layout" />
          </n-tab-pane>
          <n-tab-pane name="theme" tab="配色" display-directive="show">
            <AppearanceThemeEditor v-model="theme" :layout="layout" />
          </n-tab-pane>
        </n-tabs>

        <div class="appearance-tip" role="note">
          <i class="i-lucide:info appearance-tip__icon" aria-hidden="true" />
          <p>
            {{ tipText }}
          </p>
        </div>

        <template #footer>
          <AppearanceRestoreActions />
        </template>
      </n-drawer-content>
    </n-drawer>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useAppStore } from '@/store'
import AppearanceRestoreActions from './appearance/AppearanceRestoreActions.vue'
import AppearanceThemeEditor from './appearance/AppearanceThemeEditor.vue'
import LayoutPicker from './appearance/LayoutPicker.vue'

defineProps({ showTrigger: { type: Boolean, default: true } })
const appStore = useAppStore()
const activeTab = ref('layout')
const layout = computed({ get: () => appStore.layout, set: value => appStore.chooseLayout(value) })
const theme = computed({ get: () => appStore.themeConfig, set: value => appStore.setThemeConfig(value) })

const tipText = computed(() => {
  if (activeTab.value === 'theme') {
    return '此处配色仅临时预览当前会话，刷新后仍以租户管理中的品牌配色为准；永久生效请到「租户管理」保存。可用底部「恢复租户外观」立即回到租户配置。'
  }
  return '切换即时生效，只影响当前会话；空白布局保留右侧恢复入口。租户默认布局和品牌配色请在租户管理中保存；可用底部「恢复租户外观」立即回到租户配置。'
})
</script>

<style scoped>
.layout-setting-entry {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border: 1px solid var(--border-light);
  border-radius: 6px;
  background: var(--bg-primary);
  color: var(--text-secondary);
  cursor: pointer;
  box-shadow: 0 2px 8px rgb(0 0 0 / 6%);
}

.layout-setting-entry:hover {
  border-color: var(--primary-color);
  color: var(--primary-color);
}

.layout-setting-entry i {
  width: 18px;
  height: 18px;
}

.appearance-tabs {
  margin-top: 2px;
}

.appearance-tabs :deep(.n-tab-pane) {
  padding-top: 14px;
}

.appearance-tip {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  margin-top: 16px;
  padding: 10px 12px;
  border: 1px solid color-mix(in srgb, var(--primary-color, #356de0) 18%, transparent);
  border-radius: 6px;
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, #fff);
  color: color-mix(in srgb, var(--primary-color, #356de0) 72%, #0f172a);
}

.appearance-tip__icon {
  flex-shrink: 0;
  width: 16px;
  height: 16px;
  margin-top: 1px;
  color: var(--primary-color, #356de0);
}

.appearance-tip p {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
}
</style>
