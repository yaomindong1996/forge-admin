<script setup>
import { debounce } from 'lodash-es'
import { NAlert, NButton, NEmpty, NModal, NSelect, NSpin, NTag } from 'naive-ui'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { getRolePermissionPreview, listRolePreviewSubjects } from '@/api/system/rolePermissionPreview'

const props = defineProps({
  roleId: { type: [String, Number], required: true },
  clientCode: { type: String, required: true },
  resourceId: { type: [String, Number], required: true },
  pageName: { type: String, default: '' },
})
const emit = defineEmits(['close'])

const fieldLabels = {
  INHERIT: '沿用页面默认',
  EDITABLE: '可编辑',
  READ_ONLY: '仅查看',
  MASKED: '脱敏',
  HIDDEN: '隐藏',
}
const scopeSourceLabels = {
  ROLE_DEFAULT: '角色默认',
  PAGE_OVERRIDE: '页面覆盖',
  USER_TYPE: '用户类型',
  PERSONAL_FALLBACK: '个人数据兜底',
  PAGE_POLICY: '页面运行策略',
}
const scopeTypeLabels = {
  ALL: '全部数据',
  SELF: '个人数据',
  ORG: '本组织数据',
  ORG_AND_CHILD: '本组织及子组织',
  CUSTOM: '自定义组织',
  TENANT_ALL: '本租户数据',
  REGION: '本行政区划',
}
const subjectOptions = ref([])
const selected = ref(null)
const subjectsLoading = ref(false)
const subjectsError = ref('')
const previewLoading = ref(false)
const previewError = ref('')
const preview = ref(null)
const sectionKey = ref('')
let memberRequest = 0
let previewRequest = 0

const options = computed(() => {
  const items = new Map(subjectOptions.value.map(item => [item.value, item]))
  if (selected.value)
    items.set(selected.value.value, selected.value)
  return [...items.values()]
})
const sections = computed(() => preview.value?.sections || [])
const sectionOptions = computed(() => sections.value.map(section => ({
  label: section.title,
  value: section.key,
})))
const activeSection = computed(() => sections.value.find(section => section.key === sectionKey.value)
  || sections.value[0]
  || preview.value)
const scopeSources = computed(() => activeSection.value?.dataScope?.sources || [])
const dialogTitle = computed(() => {
  const name = preview.value?.pageName || props.pageName
  return name ? `生效权限 · ${name}` : '生效权限'
})
const sharedActionRestriction = computed(() => {
  const actions = activeSection.value?.actions || []
  const reason = actions[0]?.reason
  return actions.length > 1 && actions.every(action => !action.allowed && action.reason === reason) ? reason : ''
})

async function loadSubjects(keyword = '') {
  const requestId = ++memberRequest
  subjectsLoading.value = true
  subjectsError.value = ''
  try {
    const response = await listRolePreviewSubjects(props.roleId, keyword)
    if (response.code !== 200)
      throw new Error(response.message)
    if (requestId === memberRequest) {
      subjectOptions.value = response.data.map(member => ({
        label: `${member.userName}${member.account !== member.userName ? ` (@${member.account})` : ''} · ${member.orgName}`,
        value: `${member.userId}:${member.orgId}`,
        member,
      }))
    }
  }
  catch (error) {
    if (requestId === memberRequest)
      subjectsError.value = error?.message || '获取角色成员失败'
  }
  finally {
    if (requestId === memberRequest)
      subjectsLoading.value = false
  }
}

const searchSubjects = debounce(loadSubjects, 240)

async function loadPreview() {
  const requestId = ++previewRequest
  preview.value = null
  sectionKey.value = ''
  previewError.value = ''
  previewLoading.value = !!selected.value
  if (!selected.value)
    return
  const { userId, orgId } = selected.value.member
  try {
    const response = await getRolePermissionPreview(props.roleId, {
      userId,
      orgId,
      resourceId: props.resourceId,
      clientCode: props.clientCode,
    })
    if (response.code !== 200)
      throw new Error(response.message)
    if (requestId === previewRequest)
      preview.value = response.data
  }
  catch (error) {
    if (requestId === previewRequest)
      previewError.value = error?.message || '获取生效权限失败'
  }
  finally {
    if (requestId === previewRequest)
      previewLoading.value = false
  }
}

watch(selected, loadPreview)
onMounted(() => loadSubjects())
onBeforeUnmount(() => {
  searchSubjects.cancel()
  memberRequest++
  previewRequest++
})
</script>

<template>
  <NModal
    show
    preset="card"
    :title="dialogTitle"
    :style="{ width: 'min(720px, calc(100vw - 24px))' }"
    @update:show="emit('close')"
  >
    <div class="role-preview">
      <label for="role-preview-subject">成员与组织</label>
      <NSelect
        :value="selected?.value"
        :options="options"
        :loading="subjectsLoading"
        :input-props="{ 'id': 'role-preview-subject', 'aria-label': '成员与组织' }"
        :consistent-menu-width="false"
        filterable
        remote
        clearable
        placeholder="搜索角色成员或组织"
        @search="searchSubjects"
        @update:value="(_, option) => selected = option"
      >
        <template #empty>
          未找到可预览的普通角色成员
        </template>
      </NSelect>
      <span class="role-preview__note">预览基于已保存的权限设置。</span>
      <NAlert v-if="subjectsError" type="error" :show-icon="false">
        {{ subjectsError }}
        <NButton text type="primary" @click="loadSubjects()">
          重试
        </NButton>
      </NAlert>
      <NAlert v-else-if="previewError" type="error" :show-icon="false">
        {{ previewError }}
        <NButton text type="primary" @click="loadPreview">
          重试
        </NButton>
      </NAlert>
      <NSpin v-else :show="previewLoading">
        <div v-if="preview" class="role-preview__result">
          <dl class="role-preview__summary">
            <div>
              <dt>当前角色</dt>
              <dd>{{ preview.roles.map(role => role.name).join('、') }}</dd>
            </div>
            <div>
              <dt>页面入口</dt>
              <dd>{{ preview.page.reason }}</dd>
            </div>
          </dl>
          <div v-if="sectionOptions.length > 1" class="role-preview__section-selector">
            <label for="role-preview-section">业务区块</label>
            <NSelect
              :value="activeSection.key"
              :options="sectionOptions"
              :input-props="{ 'id': 'role-preview-section', 'aria-label': '业务区块' }"
              @update:value="sectionKey = $event"
            />
          </div>
          <dl v-if="scopeSources.length || activeSection.dataScope.description !== preview.page.reason" class="role-preview__summary">
            <div>
              <dt>数据范围</dt>
              <dd>{{ activeSection.dataScope.description }}</dd>
            </div>
            <div v-if="scopeSources.length">
              <dt>范围来源</dt>
              <dd>
                <ul class="role-preview__sources">
                  <li v-for="source in scopeSources" :key="`${source.kind}:${source.roleId ?? ''}`">
                    {{ scopeSourceLabels[source.kind] || '数据范围规则' }}
                    <span v-if="source.roleName"> · {{ source.roleName }}</span>
                    <span v-if="source.kind === 'PAGE_OVERRIDE' && source.roleDefaultScope">
                      （角色默认 {{ scopeTypeLabels[source.roleDefaultScope] }}）
                    </span>
                  </li>
                </ul>
              </dd>
            </div>
          </dl>
          <NAlert v-if="sharedActionRestriction" type="info" :show-icon="false">
            {{ sharedActionRestriction }}
          </NAlert>
          <section v-else-if="activeSection.actions.length" aria-label="操作权限" class="role-preview__actions">
            <NTag
              v-for="action in activeSection.actions" :key="action.key" size="small"
              :type="action.condition ? 'warning' : action.allowed ? 'success' : 'default'" :title="action.condition || action.reason"
            >
              {{ action.label }} · {{ action.condition ? '按记录判定' : action.reason }}
            </NTag>
          </section>
          <ul v-if="activeSection.actions.some(action => action.condition)" class="role-preview__conditions">
            <li v-for="action in activeSection.actions.filter(action => action.condition)" :key="action.key">
              {{ action.label }} · {{ action.condition }}
            </li>
          </ul>
          <table v-if="activeSection.fields.length" class="role-preview__fields" aria-label="生效字段权限">
            <thead>
              <tr>
                <th scope="col">
                  字段
                </th>
                <th scope="col">
                  生效权限
                </th>
                <th scope="col">
                  字段规则来源
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="field in activeSection.fields" :key="field.code">
                <td>{{ field.label || field.code }}</td>
                <td>{{ fieldLabels[field.level] }}</td>
                <td>{{ field.configuredBy.join('、') || '页面或字段默认规则' }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <NEmpty v-else description="选择一位成员及其组织，查看生效权限" size="small" />
      </NSpin>
    </div>
  </NModal>
</template>

<style scoped>
.role-preview {
  display: grid;
  gap: 8px;
  max-height: 68vh;
  overflow: auto;
  padding-inline: 1px 5px;
}

.role-preview__note,
.role-preview__summary dt {
  color: var(--text-tertiary);
  font-size: 12px;
}

.role-preview__section-selector {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr);
  align-items: center;
  gap: 8px;
}

.role-preview__result {
  display: grid;
  gap: 12px;
}

.role-preview__summary {
  display: grid;
  gap: 8px;
  padding: 12px;
  margin: 0;
  border: 1px solid var(--border-light);
  border-radius: 6px;
}

.role-preview__summary div {
  display: grid;
  grid-template-columns: 72px 1fr;
  align-items: baseline;
}

.role-preview__summary dd {
  margin: 0;
}

.role-preview__sources {
  display: grid;
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;
  overflow-wrap: anywhere;
}

.role-preview__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.role-preview__conditions {
  display: grid;
  gap: 4px;
  margin: 0;
  padding-inline-start: 18px;
  color: var(--text-secondary);
  font-size: 12px;
}

.role-preview__fields {
  width: 100%;
  table-layout: fixed;
  border-collapse: collapse;
}

.role-preview__fields :is(th, td) {
  padding: 8px 6px;
  border-bottom: 1px solid var(--border-light);
  text-align: start;
  overflow-wrap: anywhere;
}
</style>
