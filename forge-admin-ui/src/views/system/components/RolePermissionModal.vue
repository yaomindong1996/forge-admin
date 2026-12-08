<script setup>
import { useDialog, useMessage } from 'naive-ui'
import { computed, ref, toRef, watch } from 'vue'
import { useDict } from '@/composables/useDict'
import { useUserStore } from '@/store'
import { toNumberDictOptions } from '@/utils/dict-options'
import { resolveManageableDataScopeOptions, ROLE_DATA_SCOPE } from '../role-data-scope'
import RolePermissionPreviewDialog from './RolePermissionPreviewDialog.vue'
import RolePermissionSettings from './RolePermissionSettings.vue'
import { useRoleAuthorization } from './useRoleAuthorization'

defineOptions({ name: 'RolePermissionModal' })

const props = defineProps({
  show: { type: Boolean, default: false },
  role: { type: Object, default: () => ({}) },
  initialFocus: { type: Object, default: null },
})
const emit = defineEmits(['update:show', 'saved'])
const dialog = useDialog()
const message = useMessage()
const user = useUserStore()
const { dict } = useDict('sys_role_data_scope')
const workspace = ref(null)
const saving = ref(false)
const previewVisible = ref(false)
const {
  clients,
  clientCode,
  resourceTree,
  checkedKeys,
  scopes,
  loading,
  loadError,
  hasResourceChanges,
  hasScopeChanges,
  loadAuthorization,
  retryAuthorization,
  saveScopes,
  saveResources,
} = useRoleAuthorization(toRef(props, 'role'))

const dataScopeLabels = computed(() => {
  const labels = toNumberDictOptions(dict.value.sys_role_data_scope)
  if (scopes.value.organizations && !labels.some(option => option.value === ROLE_DATA_SCOPE.CUSTOM))
    return [...labels, { label: '自定义组织', value: ROLE_DATA_SCOPE.CUSTOM }]
  return labels
})
const dataScopeOptions = computed(() => resolveManageableDataScopeOptions(dataScopeLabels.value, user))
const fieldChangeCount = computed(() => workspace.value?.fieldChangeCount ?? 0)
const previewPage = computed(() => workspace.value?.focusedPage)
const previewResourceId = computed(() => previewPage.value?.accessItem?.resourceIds?.[0])
const dirty = computed(() => fieldChangeCount.value > 0 || hasResourceChanges.value || hasScopeChanges.value)
const missingCustomOrganizations = computed(() => hasScopeChanges.value && !scopes.value.customOrgIds?.length
  && [scopes.value.defaultDataScope, ...scopes.value.modules.map(module => module.dataScope)].includes(ROLE_DATA_SCOPE.CUSTOM))
const saveDisabled = computed(() => loading.value || !!loadError.value || !dirty.value || missingCustomOrganizations.value)
const savedSections = ref([])
const pendingSections = computed(() => [
  hasResourceChanges.value && '功能权限',
  hasScopeChanges.value && '数据范围',
  fieldChangeCount.value > 0 && '字段权限',
].filter(Boolean))

watch([() => props.show, () => props.role.id], ([show, roleId]) => {
  if (show && roleId) {
    savedSections.value = []
    loadAuthorization()
  }
}, { immediate: true })
watch([() => props.show, () => props.role.id, clientCode, previewResourceId], () => {
  previewVisible.value = false
})

function confirmDiscard(hasDraft, content, proceed) {
  if (!hasDraft) {
    proceed()
    return
  }
  dialog.warning({
    title: '放弃未保存的权限修改？',
    content,
    positiveText: '放弃并继续',
    negativeText: '继续编辑',
    onPositiveClick: proceed,
  })
}

function requestClose() {
  if (!saving.value)
    confirmDiscard(dirty.value, '关闭后会清除未保存的配置。', () => emit('update:show', false))
}

function changeClient(nextClient) {
  if (saving.value || loading.value || nextClient === clientCode.value)
    return
  confirmDiscard(hasResourceChanges.value || fieldChangeCount.value > 0, '切换后会清除当前客户端的功能权限草稿和当前页面的字段权限草稿。', () => loadAuthorization(nextClient))
}

async function saveFields() {
  if (!await workspace.value?.saveFields())
    throw new Error('字段权限暂时无法保存，请重试')
}

async function submit() {
  if (saving.value || saveDisabled.value)
    return
  const operations = [
    fieldChangeCount.value > 0 && { name: '字段权限', save: saveFields },
    hasScopeChanges.value && { name: '数据范围', save: saveScopes },
    hasResourceChanges.value && { name: '功能权限', save: saveResources },
  ].filter(Boolean)

  saving.value = true
  try {
    for (const operation of operations) {
      await operation.save()
      savedSections.value = [...new Set([...savedSections.value, operation.name])]
    }
    message.success('角色权限配置已保存')
    emit('update:show', false)
    emit('saved')
  }
  catch (error) {
    const savedHint = savedSections.value.length ? `${savedSections.value.join('、')}已保存。` : ''
    message.error(`${savedHint}${error?.message || '权限保存失败，请重试'}`)
    if (savedSections.value.length)
      emit('saved')
  }
  finally {
    saving.value = false
  }
}
</script>

<template>
  <n-modal
    :show="show"
    preset="card"
    class="role-permission-modal"
    style="width: 100vw; max-width: 100vw"
    :mask-closable="false"
    :closable="false"
    @update:show="requestClose"
  >
    <div v-if="show" class="auth-modal-content">
      <header class="auth-workspace-header">
        <div class="auth-header-main">
          <div class="auth-breadcrumb">
            <span>角色综合授权</span>
            <span class="auth-breadcrumb-divider">/</span>
            <span class="auth-role-badge">
              <i class="i-material-symbols:business-center" aria-hidden="true" />
              {{ role.roleName || '-' }}
            </span>
          </div>
          <div class="auth-role-key">
            {{ role.roleKey || '-' }}
          </div>
        </div>

        <div v-if="clients.length > 1" class="auth-client-picker" :inert="saving || loading">
          <n-tabs
            type="segment"
            size="small"
            class="auth-client-switch"
            role="group"
            aria-label="选择客户端"
            :value="clientCode"
            @update:value="changeClient"
          >
            <n-tab
              v-for="client in clients"
              :key="client.clientCode"
              :name="client.clientCode"
              role="button"
              tabindex="0"
              :aria-pressed="client.clientCode === clientCode"
              @keydown.enter.prevent="changeClient(client.clientCode)"
              @keydown.space.prevent="changeClient(client.clientCode)"
            >
              {{ client.clientName }}
            </n-tab>
          </n-tabs>
        </div>
        <span v-else-if="clients.length" class="auth-client-badge">{{ clients[0].clientName }}</span>
      </header>

      <n-alert v-if="loadError" type="error" :show-icon="false" class="auth-load-alert">
        {{ loadError }}
        <n-button text type="primary" @click="retryAuthorization">
          重新加载
        </n-button>
      </n-alert>

      <RolePermissionSettings
        :key="`${role.id}:${clientCode}`"
        ref="workspace"
        v-model:checked-keys="checkedKeys"
        v-model:data-scope-settings="scopes"
        :role="role"
        :initial-focus="initialFocus"
        :resource-tree="resourceTree"
        :loading="loading"
        :data-scope-loading="loading"
        :data-scope-options="dataScopeOptions"
        :data-scope-labels="dataScopeLabels"
        :link-page-and-actions="false"
        :inert="saving || !!loadError"
        :aria-busy="saving"
      />

      <footer class="auth-footer">
        <span class="auth-footer-status" role="status">
          {{ missingCustomOrganizations ? '请选择至少一个可见组织' : dirty ? `${pendingSections.join('、')}有改动待保存` : '设置适用于当前角色' }}
        </span>
        <div class="auth-header-actions">
          <n-button
            v-if="user.isAdmin || user.isTenantAdmin"
            secondary
            :disabled="!previewResourceId || loading || saving"
            :title="previewResourceId ? '查看该页面的已保存权限' : '先在左侧选择业务页面'"
            @click="previewVisible = true"
          >
            生效预览
          </n-button>
          <n-button :disabled="saving" @click="requestClose">
            取消
          </n-button>
          <n-button type="primary" :loading="saving" :disabled="saveDisabled" @click="submit">
            保存配置
          </n-button>
        </div>
      </footer>
    </div>
  </n-modal>
  <RolePermissionPreviewDialog
    v-if="previewVisible"
    :role-id="role.id"
    :client-code="clientCode"
    :resource-id="previewResourceId"
    :page-name="previewPage?.name"
    @close="previewVisible = false"
  />
</template>

<style scoped src="./role-permission-modal.css"></style>
