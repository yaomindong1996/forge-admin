<script setup>
import { NButton, NDropdown } from 'naive-ui'
import { computed } from 'vue'
import { getMoreActionOptions } from '../menu-tree-presentation'

const props = defineProps({
  resource: { type: Object, required: true },
  active: { type: Boolean, default: false },
})
const emit = defineEmits(['action'])

const visible = computed(() => Number(props.resource.visible) === 1)
const shortcuts = computed(() => [
  { key: 'add', label: '新增下级', icon: 'i-lucide:plus' },
  { key: 'edit', label: '编辑', icon: 'i-lucide:pencil' },
  { key: 'visibility', label: visible.value ? '隐藏' : '显示', icon: visible.value ? 'i-lucide:eye' : 'i-lucide:eye-off', wide: true },
  { key: 'delete', label: '删除', icon: 'i-lucide:trash-2', wide: true },
])
const options = computed(() => [
  { key: 'addSibling', label: '新增同级' },
  { key: 'add', label: '新增下级' },
  ...getMoreActionOptions(props.resource, true),
])
</script>

<template>
  <div class="menu-directory-actions" :class="{ 'is-active': active }" @click.stop @keydown.enter.stop @keydown.space.stop>
    <div class="menu-directory-actions__shortcuts">
      <NButton
        v-for="action in shortcuts"
        :key="action.key"
        quaternary
        size="tiny"
        class="menu-directory-actions__button"
        :class="{ 'is-wide': action.wide, 'is-danger': action.key === 'delete', 'is-add': action.key === 'add' }"
        :title="action.label"
        :aria-label="`${action.label} ${resource.label}`"
        @click="emit('action', action.key, resource.id)"
      >
        <template #icon>
          <i :class="action.icon" aria-hidden="true" />
        </template>
      </NButton>
    </div>
    <NDropdown :options="options" trigger="click" placement="bottom-end" @select="key => emit('action', key, resource.id)">
      <NButton
        quaternary
        size="tiny"
        class="menu-directory-actions__button"
        :aria-label="`${resource.label} 目录操作`"
        title="更多目录操作"
      >
        <template #icon>
          <i class="i-lucide:ellipsis" aria-hidden="true" />
        </template>
      </NButton>
    </NDropdown>
  </div>
</template>

<style scoped>
.menu-directory-actions {
  display: flex;
  flex: none;
  align-items: center;
}

.menu-directory-actions__shortcuts {
  display: none;
  align-items: center;
}

.menu-directory-actions.is-active .menu-directory-actions__shortcuts,
.menu-directory-actions:focus-within .menu-directory-actions__shortcuts {
  display: flex;
}

.menu-directory-actions__button {
  width: 22px;
  padding-inline: 0;
  color: var(--text-secondary);
}

.menu-directory-actions__button.is-add {
  color: var(--primary-color, #165dff);
}

.menu-directory-actions__button.is-danger {
  color: var(--error-color, #d03050);
}

.menu-directory-actions__button.is-wide {
  display: none;
}

@container (min-width: 304px) {
  .menu-directory-actions__button.is-wide {
    display: inline-flex;
  }
}
</style>
