<script setup>
import { NAlert, NButton, NEmpty, NFormItem, NInput, NModal, NSpace, NTree } from 'naive-ui'
import { computed, ref } from 'vue'

const props = defineProps({
  organizations: { type: Array, default: () => [] },
  selection: { type: Array, default: () => [] },
  legacy: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
})
const emit = defineEmits(['apply'])
const visible = ref(false)
const draftIds = ref([])
const search = ref('')
const useAsDefault = ref(false)
const options = computed(() => {
  const nodes = new Map(props.organizations.map(org => [String(org.id), {
    key: String(org.id),
    label: org.name,
    children: [],
  }]))
  const roots = []
  for (const org of props.organizations) {
    const node = nodes.get(String(org.id))
    const parent = nodes.get(String(org.parentId))
    if (parent && parent !== node)
      parent.children.push(node)
    else
      roots.push(node)
  }
  for (const node of nodes.values()) {
    if (!node.children.length)
      delete node.children
  }
  return roots
})
const selectableIds = computed(() => new Set(props.organizations.map(org => String(org.id))))
const unavailableCount = computed(() => props.selection.filter(id => !selectableIds.value.has(String(id))).length)

function open(selectDefault = false) {
  draftIds.value = props.selection.map(String).filter(id => selectableIds.value.has(id))
  useAsDefault.value = selectDefault
  search.value = ''
  visible.value = true
}

function apply() {
  if (!draftIds.value.length)
    return
  emit('apply', [...draftIds.value], useAsDefault.value)
  visible.value = false
}

defineExpose({ open })
</script>

<template>
  <NButton size="small" :disabled="disabled" @click="open()">
    <template #icon>
      <i class="i-material-symbols:account-tree-outline" aria-hidden="true" />
    </template>
    {{ selection.length ? `可见组织（${selection.length}）` : '配置可见组织' }}
  </NButton>
  <NModal
    v-model:show="visible"
    preset="card"
    title="可见组织"
    class="role-custom-organization-modal"
    :mask-closable="false"
    :style="{ width: 'min(520px, calc(100vw - 24px))' }"
  >
    <div class="selection-body">
      <p>设为「自定义组织」的角色默认范围和页面共用这组组织。子组织需单独选择。</p>
      <NAlert v-if="legacy" type="info" :show-icon="false">
        这组组织来自历史配置。确认选择并保存后，采用「自定义组织」默认范围的数据集也会按所选组织查询。
      </NAlert>
      <NAlert v-if="unavailableCount" type="warning" :show-icon="false">
        已有 {{ unavailableCount }} 个组织不可选，保存组织选择后将移除这些关联。
      </NAlert>
      <NFormItem label="可见数据的组织" :show-feedback="false">
        <div class="organization-picker">
          <NInput v-model:value="search" placeholder="搜索组织名称" clearable />
          <NTree
            v-if="options.length"
            v-model:checked-keys="draftIds"
            :data="options"
            :pattern="search.trim()"
            :cascade="false"
            :selectable="false"
            class="organization-tree"
            block-line
            checkable
            virtual-scroll
          />
          <NEmpty v-else size="small" description="当前租户没有可选组织" />
        </div>
      </NFormItem>
      <p>角色可以分配给谁，在「适用组织」中设置。</p>
    </div>
    <template #footer>
      <NSpace justify="end" align="center">
        <span role="status">
          已选 {{ draftIds.length }} 个组织
        </span>
        <NButton @click="visible = false">
          取消
        </NButton>
        <NButton type="primary" :disabled="!draftIds.length" @click="apply">
          应用选择
        </NButton>
      </NSpace>
    </template>
  </NModal>
</template>

<style scoped>
.selection-body {
  display: grid;
  gap: 12px;
}

.selection-body p {
  margin: 0;
  color: var(--text-secondary);
  font-size: 13px;
}

.organization-picker {
  display: grid;
  width: 100%;
  gap: 8px;
}

.organization-tree {
  height: clamp(96px, 32vh, 248px);
  padding: 4px;
  border: 1px solid var(--border-light);
  border-radius: 6px;
}
</style>
