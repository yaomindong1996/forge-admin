<template>
  <div class="template-page">
    <MasterDetailWorkspace :aside-width="280">
      <template #aside>
        <div class="tpl-aside">
          <div class="tpl-aside-head">
            <div>
              <strong>{{ t('message.templateTitle') }}</strong>
              <p>{{ t('message.templateSubtitle') }}</p>
            </div>
            <NButton type="primary" size="small" @click="startCreate">
              {{ t('message.templateAdd') }}
            </NButton>
          </div>
          <n-input
            v-model:value="keyword"
            size="small"
            clearable
            :placeholder="t('message.templateSearchPlaceholder')"
          />
          <n-spin :show="listLoading" class="tpl-aside-list-spin">
            <n-scrollbar class="tpl-aside-scroll">
              <button
                v-for="item in filteredList"
                :key="item.id"
                type="button"
                class="tpl-item"
                :class="{ active: String(item.id) === String(form.id) }"
                @click="selectItem(item)"
              >
                <span class="tpl-item-name">{{ item.templateName || t('message.templateUnnamed') }}</span>
                <span class="tpl-item-meta">
                  {{ item.templateCode || '-' }}
                  <em :class="item.enabled === 1 ? 'is-on' : 'is-off'">{{ item.enabled === 1 ? t('message.templateEnabled') : t('message.templateDisabled') }}</em>
                </span>
              </button>
              <n-empty v-if="!listLoading && !filteredList.length" size="small" :description="t('message.templateEmpty')" />
            </n-scrollbar>
          </n-spin>
        </div>
      </template>

      <div class="tpl-main">
        <template v-if="editing">
          <div class="tpl-main-head">
            <div>
              <strong>{{ form.id ? (form.templateName || t('message.templateUnnamed')) : t('message.templateNew') }}</strong>
              <p>{{ form.id ? t('message.templateEditHint') : t('message.templateCreateHint') }}</p>
            </div>
            <div class="tpl-main-actions">
              <n-switch :value="form.enabled === 1" @update:value="checked => form.enabled = checked ? 1 : 0">
                <template #checked>
                  {{ t('message.templateEnabled') }}
                </template>
                <template #unchecked>
                  {{ t('message.templateDisabled') }}
                </template>
              </n-switch>
              <NButton
                v-if="form.id && !isBuiltInTemplate(form.templateCode)"
                size="small"
                quaternary
                type="error"
                :loading="saving"
                @click="confirmRemove"
              >
                {{ t('message.templateDelete') }}
              </NButton>
              <NButton type="primary" size="small" :loading="saving" @click="saveItem">
                {{ t('message.templateSave') }}
              </NButton>
            </div>
          </div>

          <n-tabs v-model:value="activeTab" type="line" size="small" class="tpl-tabs">
            <n-tab-pane name="content" :tab="t('message.templateTabContent')" display-directive="show">
              <n-scrollbar class="tpl-pane-scroll">
                <div class="tpl-content">
                  <n-form
                    ref="formRef"
                    :model="form"
                    :rules="formRules"
                    label-placement="left"
                    label-width="84"
                    class="tpl-form"
                  >
                    <n-form-item :label="t('message.templateName')" path="templateName">
                      <n-input v-model:value="form.templateName" maxlength="100" :placeholder="t('message.templateNamePlaceholder')" />
                    </n-form-item>
                    <n-form-item :label="t('message.templateCode')" path="templateCode">
                      <n-input
                        :value="form.templateCode"
                        :disabled="Boolean(form.id)"
                        maxlength="50"
                        :placeholder="t('message.templateCodePlaceholder')"
                        @update:value="onTemplateCodeInput"
                      />
                      <p class="field-hint">
                        {{ t('message.templateCodeHint') }}
                      </p>
                    </n-form-item>
                    <n-form-item :label="t('message.templateUsedIn')">
                      <div class="field-row">
                        <DictSelect v-model:value="form.type" dict-type="sys_message_type" :placeholder="t('message.templateMsgType')" quick-create />
                        <DictSelect v-model:value="form.defaultChannel" dict-type="sys_message_channel" :placeholder="t('message.templateChannel')" quick-create />
                      </div>
                      <p class="field-hint">
                        {{ styleGuide }}
                      </p>
                    </n-form-item>
                  </n-form>

                  <div class="template-designer">
                    <aside class="template-variable-panel">
                      <div class="variable-panel-head">
                        <div>
                          <div class="variable-panel-title">
                            {{ t('message.templateFillable') }}
                          </div>
                          <div class="variable-panel-count">
                            {{ activeTemplateField === 'titleTemplate' ? t('message.templateInsertToTitle') : t('message.templateInsertToBody') }}
                          </div>
                        </div>
                        <n-input
                          v-model:value="variableKeyword"
                          size="small"
                          clearable
                          :placeholder="t('message.templateVarSearch')"
                        />
                      </div>
                      <div class="template-target-switch">
                        <button
                          type="button"
                          :class="{ active: activeTemplateField === 'titleTemplate' }"
                          @click="setActiveTemplateField('titleTemplate')"
                        >
                          {{ t('message.templateTitleField') }}
                        </button>
                        <button
                          type="button"
                          :class="{ active: activeTemplateField === 'contentTemplate' }"
                          @click="setActiveTemplateField('contentTemplate')"
                        >
                          {{ t('message.templateBodyField') }}
                        </button>
                      </div>
                      <n-scrollbar class="variable-scrollbar">
                        <button
                          v-for="item in visibleVariables"
                          :key="item.key"
                          type="button"
                          class="variable-row"
                          :class="{ used: item.used, custom: item.source === 'current' }"
                          @click="insertTemplateVariable(item.key)"
                        >
                          <span class="variable-name">{{ item.label }}</span>
                          <span class="variable-code">{{ formatPlaceholder(item.key) }}</span>
                        </button>
                        <button
                          v-if="canInsertCustomVariable"
                          type="button"
                          class="variable-row custom"
                          @click="addCustomVariable"
                        >
                          <span class="variable-name">{{ t('message.templateAddCustomVar') }}</span>
                          <span class="variable-code">{{ formatPlaceholder(normalizeVariableKey(variableKeyword)) }}</span>
                        </button>
                        <div v-if="visibleVariables.length === 0 && !canInsertCustomVariable" class="variable-empty">
                          {{ t('message.templateNoVar') }}
                        </div>
                      </n-scrollbar>
                    </aside>

                    <section class="template-editor-panel">
                      <div class="template-field-block">
                        <div class="template-field-head">
                          <span>{{ t('message.templateTitleField') }}</span>
                          <span>{{ t('message.templateTitleOnlyText') }}</span>
                        </div>
                        <n-input
                          :value="form.titleTemplate"
                          type="textarea"
                          :rows="2"
                          :placeholder="t('message.templateTitleExample')"
                          @focus="rememberTemplateCursor('titleTemplate', $event)"
                          @click="rememberTemplateCursor('titleTemplate', $event)"
                          @keyup="rememberTemplateCursor('titleTemplate', $event)"
                          @update:value="setTemplateField('titleTemplate', $event)"
                        />
                      </div>

                      <div class="template-field-block">
                        <div class="template-field-head">
                          <span>{{ t('message.templateBodyField') }}</span>
                          <span>{{ styleMode === 'plain' ? t('message.templatePlainText') : t('message.templateStyledText') }}</span>
                        </div>
                        <div v-if="styleSnippets.length" class="style-toolbar">
                          <button
                            v-for="snippet in styleSnippets"
                            :key="snippet.key"
                            type="button"
                            class="style-chip"
                            :title="snippet.hint"
                            @click="insertStyleSnippet(snippet)"
                          >
                            {{ snippet.label }}
                          </button>
                        </div>
                        <n-input
                          :value="form.contentTemplate"
                          type="textarea"
                          :rows="8"
                          :placeholder="contentPlaceholder"
                          @focus="rememberTemplateCursor('contentTemplate', $event)"
                          @click="rememberTemplateCursor('contentTemplate', $event)"
                          @keyup="rememberTemplateCursor('contentTemplate', $event)"
                          @update:value="setTemplateField('contentTemplate', $event)"
                        />
                      </div>

                      <div class="template-preview" :data-mode="styleMode">
                        <div class="template-preview-head">
                          {{ previewTitle }}
                        </div>
                        <div class="template-preview-title">
                          {{ renderTemplatePreview(form.titleTemplate) || t('message.templateTitlePreview') }}
                        </div>
                        <div
                          class="template-preview-content"
                          v-html="previewHtml || t('message.templateBodyPreview')"
                        />
                      </div>
                    </section>
                  </div>
                </div>
              </n-scrollbar>
            </n-tab-pane>

            <n-tab-pane name="usage" :tab="t('message.templateTabUsage')" display-directive="show">
              <n-scrollbar class="tpl-pane-scroll">
                <div class="usage-panel">
                  <section>
                    <h3>{{ t('message.templateUsageHow') }}</h3>
                    <ol>
                      <li>{{ t('message.templateUsageLi1', { code: form.templateCode || t('message.templateCode') }) }}</li>
                      <li>{{ t('message.templateUsageLi2') }}</li>
                      <li>{{ t('message.templateUsageLi3') }}</li>
                      <li>{{ t('message.templateUsageLi4') }}</li>
                    </ol>
                    <NButton size="small" secondary @click="goTrySend">
                      {{ t('message.templateTrySend') }}
                    </NButton>
                  </section>

                  <section>
                    <h3>{{ t('message.templateStyleHow') }}</h3>
                    <p class="usage-lead">
                      {{ styleGuide }}
                    </p>
                    <ul v-if="styleMode === 'card'" class="style-legend">
                      <li><span class="legend gray">{{ t('message.templateLegendGray') }}</span>{{ t('message.templateLegendGrayDesc') }}</li>
                      <li><span class="legend normal">{{ t('message.templateLegendNormal') }}</span>{{ t('message.templateLegendNormalDesc') }}</li>
                      <li><span class="legend highlight">{{ t('message.templateLegendHighlight') }}</span>{{ t('message.templateLegendHighlightDesc') }}</li>
                    </ul>
                  </section>

                  <section>
                    <h3>{{ t('message.templateForDev') }}</h3>
                    <p class="usage-lead">
                      {{ t('message.templateForDevHint') }}
                    </p>
                    <div class="code-block">
                      <div class="code-head">
                        <span>Java</span>
                        <NButton size="tiny" quaternary @click="copyText(javaExample, t('message.templateJavaCopied'))">
                          {{ t('message.templateCopy') }}
                        </NButton>
                      </div>
                      <pre><code>{{ javaExample }}</code></pre>
                    </div>
                    <div class="code-block">
                      <div class="code-head">
                        <span>{{ t('message.templateApi') }}</span>
                        <NButton size="tiny" quaternary @click="copyText(httpExample, t('message.templateHttpCopied'))">
                          {{ t('message.templateCopy') }}
                        </NButton>
                      </div>
                      <pre><code>{{ httpExample }}</code></pre>
                    </div>
                  </section>
                </div>
              </n-scrollbar>
            </n-tab-pane>
          </n-tabs>
        </template>

        <div v-else class="tpl-empty">
          <p>{{ t('message.templatePickHint') }}</p>
          <p>{{ t('message.templatePickHint2') }}</p>
        </div>
      </div>
    </MasterDetailWorkspace>
  </div>
</template>

<script setup>
import { NButton } from 'naive-ui'
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import messageApi from '@/api/message'
import MasterDetailWorkspace from '@/components/common/MasterDetailWorkspace.vue'
import DictSelect from '@/components/DictSelect.vue'
import { copy } from '@/utils/clipboard'
import {
  buildHttpTemplateExample,
  buildJavaTemplateExample,
  extractTemplateVariables,
  formatPlaceholder,
  getStyleGuide,
  getStyleSnippets,
  hasUnsupportedAtVariables,
  insertAtCursor,
  isBuiltInTemplate,
  normalizeTemplateCode,
  renderPreviewHtml,
  renderTemplatePreview,
  resolveContentStyleMode,
  SYSTEM_BUILT_IN_VARIABLES,
  TEMPLATE_VARIABLE_CATALOG,
} from './template-style'

defineOptions({ name: 'MessageTemplate' })

const { t } = useI18n()
const router = useRouter()
const list = ref([])
const listLoading = ref(false)
const saving = ref(false)
const keyword = ref('')
const editing = ref(false)
const activeTab = ref('content')
const formRef = ref(null)
const form = reactive(createEmptyForm())
const activeTemplateField = ref('contentTemplate')
const variableKeyword = ref('')
const templateCursorMap = ref({
  titleTemplate: null,
  contentTemplate: null,
})

const filteredList = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  if (!query)
    return list.value
  return list.value.filter(item => `${item.templateName || ''} ${item.templateCode || ''}`.toLowerCase().includes(query))
})
const styleMode = computed(() => resolveContentStyleMode({
  channel: form.defaultChannel,
  templateCode: form.templateCode,
}))
const styleSnippets = computed(() => getStyleSnippets(styleMode.value))
const styleGuide = computed(() => getStyleGuide(styleMode.value))
const previewTitle = computed(() => {
  if (styleMode.value === 'card')
    return t('message.templatePreviewWecom')
  if (styleMode.value === 'markdown')
    return t('message.templatePreviewDing')
  if (styleMode.value === 'plain')
    return t('message.templatePreviewSms')
  return t('message.templateBodyPreview')
})
const contentPlaceholder = computed(() => {
  if (styleMode.value === 'card')
    return t('message.templateHintCard')
  if (styleMode.value === 'markdown')
    return t('message.templateHintMd')
  if (styleMode.value === 'plain')
    return t('message.templateHintPlain', { code: formatPlaceholder('code') })
  return t('message.templateHintHtml')
})
const previewHtml = computed(() => renderPreviewHtml(form.contentTemplate, styleMode.value))
const usedVariables = computed(() => extractTemplateVariables(form.titleTemplate, form.contentTemplate))
const visibleVariables = computed(() => {
  const query = String(variableKeyword.value || '').trim().toLowerCase()
  const variables = resolveTemplateVariables()
  if (!query)
    return variables
  return variables.filter(item => item.key.toLowerCase().includes(query) || item.label.toLowerCase().includes(query))
})
const canInsertCustomVariable = computed(() => {
  const key = normalizeVariableKey(variableKeyword.value)
  if (!/^[a-z_]\w*$/i.test(key))
    return false
  return !resolveTemplateVariables().some(item => item.key === key)
})
const javaExample = computed(() => buildJavaTemplateExample({
  templateCode: form.templateCode,
  variables: usedVariables.value,
}))
const httpExample = computed(() => buildHttpTemplateExample({
  templateCode: form.templateCode,
  variables: usedVariables.value,
}))
const formRules = computed(() => ({
  templateName: { required: true, message: t('message.templateNameRequired'), trigger: 'blur' },
  templateCode: { required: true, message: t('message.templateCodeRequired'), trigger: 'blur' },
}))

function createEmptyForm() {
  return {
    id: null,
    templateName: '',
    templateCode: '',
    type: 'SYSTEM',
    defaultChannel: 'WEB',
    titleTemplate: '',
    contentTemplate: '',
    enabled: 1,
    remark: '',
  }
}

function applyForm(source = {}) {
  Object.assign(form, createEmptyForm(), source)
}

function onTemplateCodeInput(value) {
  form.templateCode = normalizeTemplateCode(value)
}

function resolveTemplateVariables() {
  const usedKeys = new Set(usedVariables.value)
  const catalog = TEMPLATE_VARIABLE_CATALOG[form.templateCode] || []
  const variableMap = new Map()
  SYSTEM_BUILT_IN_VARIABLES.forEach((item) => {
    variableMap.set(item.key, { ...item, used: usedKeys.has(item.key), source: 'system' })
  })
  catalog.forEach((item) => {
    variableMap.set(item.key, { ...item, used: usedKeys.has(item.key), source: 'backend' })
  })
  usedKeys.forEach((key) => {
    if (!variableMap.has(key))
      variableMap.set(key, { key, label: key, used: true, source: 'current' })
  })
  return Array.from(variableMap.values())
}

function normalizeVariableKey(value) {
  return String(value || '').trim().replace(/^\$\{|\}$/g, '').replace(/^@/, '')
}

function setActiveTemplateField(field) {
  activeTemplateField.value = field
}

function setTemplateField(field, value) {
  setActiveTemplateField(field)
  form[field] = value
}

function rememberTemplateCursor(field, event) {
  setActiveTemplateField(field)
  const target = event?.target
  if (!target || typeof target.selectionStart !== 'number')
    return
  templateCursorMap.value = {
    ...templateCursorMap.value,
    [field]: target.selectionStart,
  }
}

function insertIntoActiveField(snippet) {
  const field = activeTemplateField.value || 'contentTemplate'
  const result = insertAtCursor(form[field], snippet, templateCursorMap.value[field])
  form[field] = result.value
  templateCursorMap.value = {
    ...templateCursorMap.value,
    [field]: result.cursor,
  }
}

function insertTemplateVariable(key) {
  insertIntoActiveField(formatPlaceholder(key))
}

function addCustomVariable() {
  insertTemplateVariable(normalizeVariableKey(variableKeyword.value))
  variableKeyword.value = ''
}

function insertStyleSnippet(snippet) {
  activeTemplateField.value = 'contentTemplate'
  insertIntoActiveField(snippet.insert)
}

async function loadList(keepSelection = true) {
  listLoading.value = true
  try {
    const res = await messageApi.getTemplatePage({
      pageNum: 1,
      pageSize: 200,
    })
    list.value = res?.data?.records || []
    if (keepSelection && form.id) {
      const current = list.value.find(item => String(item.id) === String(form.id))
      if (current)
        applyForm(current)
    }
  }
  catch (error) {
    list.value = []
    window.$message?.error(error?.message || t('message.templateLoadFailed'))
  }
  finally {
    listLoading.value = false
  }
}

function startCreate() {
  editing.value = true
  activeTab.value = 'content'
  applyForm()
}

function selectItem(item) {
  editing.value = true
  activeTab.value = 'content'
  applyForm(item)
}

async function saveItem() {
  try {
    await formRef.value?.validate()
  }
  catch {
    activeTab.value = 'content'
    return
  }
  if (!String(form.contentTemplate || '').trim()) {
    window.$message?.warning(t('message.templateBodyRequired'))
    activeTab.value = 'content'
    return
  }
  if (hasUnsupportedAtVariables(form.titleTemplate, form.contentTemplate)) {
    window.$message?.warning(t('message.templateAtVarWarning', { token: formatPlaceholder('变量') }))
    return
  }
  saving.value = true
  try {
    const payload = {
      id: form.id,
      templateName: form.templateName.trim(),
      templateCode: normalizeTemplateCode(form.templateCode),
      type: form.type || 'SYSTEM',
      defaultChannel: form.defaultChannel || 'WEB',
      titleTemplate: String(form.titleTemplate || '').trim(),
      contentTemplate: String(form.contentTemplate || '').trim(),
      enabled: form.enabled === 1 ? 1 : 0,
      remark: form.remark?.trim() || '',
    }
    if (payload.id)
      await messageApi.updateTemplate(payload)
    else
      await messageApi.createTemplate(payload)
    window.$message?.success(t('message.templateSaved'))
    await loadList(false)
    const saved = list.value.find(item => item.templateCode === payload.templateCode)
    if (saved) {
      applyForm(saved)
      editing.value = true
    }
    activeTab.value = 'usage'
  }
  catch (error) {
    window.$message?.error(error?.message || t('message.templateSaveFailed'))
  }
  finally {
    saving.value = false
  }
}

function confirmRemove() {
  window.$dialog?.warning({
    title: t('message.templateDeleteTitle'),
    content: t('message.templateDeleteContent'),
    positiveText: t('message.templateDelete'),
    negativeText: t('message.listConfirmCancel'),
    onPositiveClick: removeItem,
  })
}

async function removeItem() {
  if (!form.id)
    return
  saving.value = true
  try {
    await messageApi.deleteTemplate(form.id)
    window.$message?.success(t('message.templateDeleted'))
    applyForm()
    editing.value = false
    await loadList(false)
  }
  catch (error) {
    window.$message?.error(error?.message || t('message.templateDeleteFailed'))
  }
  finally {
    saving.value = false
  }
}

function goTrySend() {
  router.push('/message/manage')
}

function copyText(text, successMsg) {
  copy(text, successMsg)
}

onMounted(async () => {
  await loadList(false)
  if (list.value[0])
    selectItem(list.value[0])
})
</script>

<style scoped>
.template-page {
  height: 100%;
  min-height: 0;
  color: var(--text-primary, #0f172a);
}

.tpl-aside,
.tpl-main {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.tpl-aside {
  gap: 10px;
  padding: 12px;
}

.tpl-aside-head,
.tpl-main-head {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  justify-content: space-between;
}

.tpl-aside-head strong {
  display: block;
  color: var(--text-primary, #0f172a);
  font-size: 15px;
  font-weight: 600;
  line-height: 22px;
}

.tpl-main-head strong {
  display: block;
  color: var(--text-primary, #0f172a);
  font-size: 16px;
  font-weight: 600;
  line-height: 24px;
}

.tpl-aside-head p,
.tpl-main-head p,
.field-hint,
.usage-lead {
  margin: 2px 0 0;
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
  line-height: 18px;
}

.tpl-search-icon,
.tpl-empty-icon {
  width: 14px;
  height: 14px;
  color: var(--text-tertiary, #94a3b8);
}

.tpl-aside-list-spin,
.tpl-aside-scroll,
.tpl-tabs,
.tpl-pane-scroll {
  flex: 1;
  min-height: 0;
}

.tpl-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 100%;
  margin-bottom: 4px;
  padding: 9px 10px;
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease;
}

.tpl-item:hover {
  background: var(--bg-secondary, #f6f8fb);
}

.tpl-item.active {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 22%, transparent);
  background: color-mix(in srgb, var(--primary-color, #356de0) 10%, var(--bg-primary, #fff));
}

.tpl-item-name {
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  font-weight: 500;
  line-height: 20px;
}

.tpl-item.active .tpl-item-name {
  color: color-mix(in srgb, var(--primary-color, #356de0) 72%, #0f172a);
}

.tpl-item-meta {
  display: flex;
  gap: 8px;
  align-items: center;
  min-width: 0;
  color: var(--text-tertiary, #94a3b8);
  font-size: 11px;
  line-height: 16px;
}

.tpl-item-code {
  min-width: 0;
  overflow: hidden;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tpl-status {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 6px;
  border: 1px solid transparent;
  border-radius: 4px;
  font-size: 11px;
  font-style: normal;
  font-weight: 500;
  line-height: 1;
}

.tpl-status.is-on {
  border-color: color-mix(in srgb, var(--success-color, #18a058) 28%, transparent);
  background: color-mix(in srgb, var(--success-color, #18a058) 10%, #fff);
  color: color-mix(in srgb, var(--success-color, #18a058) 86%, #0f172a);
}

.tpl-status.is-off {
  border-color: var(--border-light, #e5e7eb);
  background: var(--bg-secondary, #f6f8fb);
  color: var(--text-tertiary, #94a3b8);
}

.tpl-main-head {
  padding: 12px 16px;
  border-bottom: 1px solid var(--border-light, #eef2f6);
}

.tpl-main-actions {
  display: flex;
  flex-shrink: 0;
  gap: 8px;
  align-items: center;
}

.tpl-tabs {
  padding: 0 16px 12px;
}

.tpl-tabs :deep(.n-tabs-nav) {
  margin-top: 2px;
}

.tpl-tabs :deep(.n-tabs-tab) {
  font-size: 13px;
}

.tpl-tabs :deep(.n-tabs-pane-wrapper),
.tpl-tabs :deep(.n-tab-pane) {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.tpl-content {
  padding: 12px 4px 24px;
}

.tpl-form {
  max-width: 760px;
  margin-bottom: 14px;
}

.tpl-form :deep(.n-form-item-label) {
  color: var(--text-secondary, #475569);
}

.tpl-form :deep(.n-form-item-blank) {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  width: 100%;
}

.tpl-form :deep(.ai-form-quick-create-trigger) {
  color: var(--primary-color, #356de0);
}

.tpl-form :deep(.ai-form-quick-create-trigger:hover:not(.is-disabled):not(:disabled)) {
  background: color-mix(in srgb, var(--primary-color, #356de0) 12%, transparent);
  color: var(--primary-color, #356de0);
}

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  width: 100%;
}

.template-designer {
  display: grid;
  grid-template-columns: 248px minmax(0, 1fr);
  gap: 12px;
  width: 100%;
}

.template-variable-panel {
  min-width: 0;
  padding: 12px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 6px;
  background: var(--bg-secondary, #f6f8fb);
}

.variable-panel-head {
  display: grid;
  gap: 8px;
}

.variable-panel-title {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  font-weight: 600;
}

.variable-panel-title i {
  width: 14px;
  height: 14px;
  color: var(--primary-color, #356de0);
}

.variable-panel-count {
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
  line-height: 18px;
}

.template-target-switch {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 0;
  margin: 10px 0;
  padding: 3px;
  border-radius: 6px;
  background: color-mix(in srgb, var(--border-light, #e5e7eb) 70%, #e8edf3);
}

.template-target-switch button {
  height: 28px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--text-secondary, #64748b);
  cursor: pointer;
  font-size: 12px;
  font-weight: 500;
  transition:
    background-color 0.15s ease,
    color 0.15s ease,
    box-shadow 0.15s ease;
}

.template-target-switch button.active {
  background: var(--bg-primary, #fff);
  color: var(--primary-color, #356de0);
  box-shadow: 0 1px 2px rgb(15 23 42 / 6%);
}

.variable-scrollbar {
  max-height: 360px;
}

.variable-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  align-items: center;
  width: 100%;
  min-height: 34px;
  margin-bottom: 4px;
  padding: 6px 8px;
  border: 1px solid transparent;
  border-radius: 4px;
  background: color-mix(in srgb, var(--bg-primary, #fff) 88%, #e8edf3);
  cursor: pointer;
  text-align: left;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}

.variable-row:hover {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 28%, transparent);
  background: var(--bg-primary, #fff);
}

.variable-row.used {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 22%, transparent);
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, #fff);
}

.variable-row.custom {
  border-style: dashed;
}

.variable-name {
  overflow: hidden;
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.variable-code {
  color: var(--text-tertiary, #94a3b8);
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
}

.variable-empty {
  padding: 24px 0;
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
  text-align: center;
}

.template-editor-panel {
  display: grid;
  gap: 12px;
  min-width: 0;
}

.template-field-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  font-weight: 600;
}

.template-field-head span:last-child {
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
  font-weight: 400;
}

.style-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.style-chip {
  height: 26px;
  padding: 0 10px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 4px;
  background: var(--bg-primary, #fff);
  color: var(--text-secondary, #475569);
  cursor: pointer;
  font-size: 12px;
  transition:
    border-color 0.15s ease,
    color 0.15s ease,
    background-color 0.15s ease;
}

.style-chip:hover {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 40%, transparent);
  color: var(--primary-color, #356de0);
}

.style-chip--gray:hover {
  border-color: color-mix(in srgb, var(--text-tertiary, #94a3b8) 45%, transparent);
  color: var(--text-secondary, #64748b);
}

.style-chip--highlight:hover,
.style-chip--b:hover,
.style-chip--link:hover {
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, #fff);
}

.template-preview {
  padding: 12px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 6px;
  background: var(--bg-primary, #fff);
}

.template-preview[data-mode='card'] {
  max-width: 420px;
}

.template-preview-head {
  margin-bottom: 8px;
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
}

.template-preview-title {
  margin-bottom: 8px;
  color: var(--text-primary, #0f172a);
  font-size: 14px;
  font-weight: 600;
  line-height: 20px;
}

.template-preview-content {
  min-height: 48px;
  color: #4b5563;
  font-size: 13px;
  line-height: 20px;
  word-break: break-word;
}

.template-preview-content :deep(div) {
  margin: 2px 0;
}

.template-preview-content :deep(.gray) {
  color: var(--text-tertiary, #94a3b8);
}

.template-preview-content :deep(.normal) {
  color: #4b5563;
}

.template-preview-content :deep(.highlight) {
  color: var(--primary-color, #356de0);
}

.template-preview-content :deep(a) {
  color: var(--primary-color, #356de0);
  text-decoration: none;
}

.usage-panel {
  display: flex;
  flex-direction: column;
  gap: 18px;
  max-width: 760px;
  padding: 12px 4px 24px;
}

.usage-panel h3 {
  margin: 0 0 8px;
  color: var(--text-primary, #0f172a);
  font-size: 13px;
  font-weight: 600;
}

.usage-panel ol,
.usage-panel ul {
  margin: 0 0 10px;
  padding-left: 18px;
  color: var(--text-secondary, #475569);
  font-size: 13px;
  line-height: 22px;
}

.style-legend {
  display: grid;
  gap: 6px;
  list-style: none;
  padding-left: 0;
}

.style-legend li {
  display: flex;
  gap: 8px;
  align-items: center;
  font-size: 12px;
  color: var(--text-secondary, #475569);
}

.legend {
  display: inline-flex;
  min-width: 64px;
  justify-content: center;
  padding: 0 6px;
  border: 1px solid transparent;
  border-radius: 4px;
  font-size: 12px;
  line-height: 20px;
}

.legend.gray {
  border-color: var(--border-light, #e5e7eb);
  background: var(--bg-secondary, #f6f8fb);
  color: var(--text-tertiary, #94a3b8);
}

.legend.normal {
  border-color: var(--border-light, #e5e7eb);
  background: var(--bg-primary, #fff);
  color: #4b5563;
}

.legend.highlight {
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 24%, transparent);
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, #fff);
  color: var(--primary-color, #356de0);
}

.code-block {
  overflow: hidden;
  margin-top: 8px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 6px;
  background: var(--bg-secondary, #f6f8fb);
}

.code-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 8px;
  border-bottom: 1px solid var(--border-light, #eef2f6);
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
}

.code-block pre {
  margin: 0;
  padding: 10px 12px;
  overflow: auto;
  color: var(--text-secondary, #334155);
  font-size: 12px;
  line-height: 18px;
  white-space: pre-wrap;
}

.tpl-empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 6px;
  align-items: center;
  justify-content: center;
  padding: 24px;
  color: var(--text-tertiary, #94a3b8);
  font-size: 13px;
  line-height: 20px;
  text-align: center;
}

.tpl-empty-hero {
  width: 36px;
  height: 36px;
  margin-bottom: 6px;
  color: color-mix(in srgb, var(--primary-color, #356de0) 55%, #94a3b8);
}

@media (max-width: 960px) {
  .template-designer,
  .field-row {
    grid-template-columns: 1fr;
  }
}
</style>
