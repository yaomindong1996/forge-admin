<template>
  <n-drawer
    v-model:show="drawerVisible" :width="drawerWidth" placement="left"
    class="navigation-drawer" :style="{ background: 'var(--side-menu-bg-color)' }"
  >
    <n-drawer-content
      closable :body-style="{ overflow: 'hidden' }"
      :body-content-style="{ padding: '0', display: 'flex', flexDirection: 'column' }"
    >
      <template #header>
        <div class="drawer-brand">
          <TheLogo surface="sidebar" /><TheTitle />
        </div>
      </template>
      <div class="drawer-menu-container">
        <!-- 搜索始终查询完整授权树，便当盒的快捷分组只限制未搜索时的范围 -->
        <div class="drawer-search">
          <div v-if="group" class="drawer-group">
            <button type="button" class="drawer-back" @click="showAll">
              <i class="i-lucide:chevron-left" aria-hidden="true" />全部菜单
            </button>
            <strong :title="group.label">{{ group.label }}</strong>
          </div>
          <n-input v-model:value="searchKeyword" placeholder="搜索授权菜单" aria-label="搜索授权菜单" clearable>
            <template #prefix>
              <i class="i-lucide:search" />
            </template>
          </n-input>
          <span v-if="currentLabel" class="drawer-current" :title="currentLabel">当前页面：{{ currentLabel }}</span>
        </div>

        <!-- 只滚动菜单，标题和筛选始终可达 -->
        <SideMenu
          v-if="filteredMenus.length" :options="filteredMenus" scope="drawer"
          :collapsed-override="false" :expand-all="Boolean(searchKeyword.trim())" @select="handleSelect"
        />
        <div v-else class="drawer-empty" role="status">
          {{ searchKeyword.trim() ? '没有匹配的菜单' : '暂无可访问菜单' }}
        </div>
      </div>
      <NavigationResize
        v-if="drawerVisible && !widths.isNarrow" kind="drawer" label="菜单抽屉" measure=".navigation-drawer" inset
      />
    </n-drawer-content>
  </n-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import TheLogo from '@/components/common/TheLogo.vue'
import TheTitle from '@/components/common/TheTitle.vue'
import { useMenu } from '@/composables'
import NavigationResize from '@/layouts/components/NavigationResize.vue'
import SideMenu from '@/layouts/components/SideMenu.vue'
import { useNavigationWidthsStore } from '@/stores/layout/navigationWidths'
import { filterNavigationMenus } from '../menu-search'

const emit = defineEmits(['select'])
const route = useRoute()
const { processedMenus, activeTrail } = useMenu()
const widths = useNavigationWidthsStore()
const drawerVisible = defineModel('show', { type: Boolean, default: false })
const groupKey = defineModel('groupKey', { type: String, default: '' })
const drawerWidth = computed(() => widths.isNarrow ? 'min(360px, 100vw)' : widths.displayWidth('drawer') ?? 360)
const searchKeyword = ref('')
const group = computed(() => processedMenus.value.find(item => item.key === groupKey.value && item.children?.length))
const currentLabel = computed(() => activeTrail.value.at(-1)?.label)
const filteredMenus = computed(() => searchKeyword.value.trim()
  ? filterNavigationMenus(processedMenus.value, searchKeyword.value)
  : group.value?.children || processedMenus.value)

function showAll() {
  groupKey.value = ''
  searchKeyword.value = ''
}

function handleSelect() {
  emit('select')
  drawerVisible.value = false
}
watch(drawerVisible, (visible) => {
  if (!visible)
    showAll()
})
watch(() => route.fullPath, () => {
  drawerVisible.value = false
})
</script>

<style scoped>
.drawer-brand {
  --brand-title-text-color: var(--side-menu-text-color);
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.drawer-menu-container {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  color: var(--side-menu-text-color);
}
.drawer-search {
  flex-shrink: 0;
  display: grid;
  gap: 8px;
  padding: 12px 16px;
  border-bottom: 1px solid var(--side-menu-border-color);
}
.drawer-group {
  display: flex;
  gap: 10px;
  align-items: center;
  font-size: 13px;
}
.drawer-current,
.drawer-group strong {
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.drawer-back {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 2px;
  padding: 4px;
  border: none;
  border-radius: 4px;
  color: var(--side-menu-focus-color, var(--primary-color));
  background: transparent;
}
.drawer-back:focus-visible {
  outline: 2px solid currentColor;
}
.drawer-current {
  font-size: 12px;
}
.drawer-empty {
  flex: 1;
  display: grid;
  place-items: center;
  font-size: 13px;
}
.navigation-drawer :deep(.n-drawer-header),
.navigation-drawer :deep(.n-drawer-header__close) {
  color: var(--side-menu-text-color);
}
.navigation-drawer :deep(.n-drawer-header) {
  border-color: var(--side-menu-border-color);
}
</style>
