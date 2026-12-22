<!--
  AI 表单组件 - 通过 JSON 配置动态渲染表单

  使用示例:
  <AiForm
    :schema="formSchema"
    v-model:value="formData"
    :grid-cols="2"
    @submit="handleSubmit"
  />
-->

<template>
  <n-form
    ref="formRef"
    class="ai-form"
    :class="{ 'ai-form--search': isSearchForm }"
    :model="formValue"
    :rules="formRules"
    :label-placement="labelPlacement"
    :label-width="labelWidth"
    :label-align="labelAlign"
    :size="size"
  >
    <div class="ai-form-body" :class="{ 'ai-form-body--with-nav': showSectionNav }">
      <nav v-if="showSectionNav" ref="sectionNavRef" class="ai-form-section-nav" aria-label="表单分组导航">
        <button
          v-for="item in sectionNavItems"
          :key="item.id"
          type="button"
          class="ai-form-section-nav__item"
          :class="{ 'is-active': activeSectionId === item.id }"
          @click="scrollToSection(item.id)"
        >
          {{ item.label }}
        </button>
      </nav>

      <div class="ai-form-content">
        <AiFormLayoutNodes
          :nodes="visibleSchema"
          :form-value="formValue"
          :item-context="itemContext"
          :grid-cols="gridCols"
          :x-gap="xGap"
          :y-gap="yGap"
          :show-feedback="showFeedback"
          :keep-empty-layout-nodes="keepEmptyLayoutNodes"
          @field-change="handleFieldChange"
          @node-action="handleNodeAction"
        >
          <!-- 支持自定义插槽 -->
          <template v-for="slotName in Object.keys($slots)" #[slotName]="slotProps">
            <slot :name="slotName" v-bind="slotProps" />
          </template>

          <template v-if="hasInlineActions" #gridAppend>
            <!-- 表单操作区域 -->
            <n-gi
              :span="actionCellSpan"
              class="af-action-cell"
              :class="{ 'af-action-cell--search': isSearchForm }"
            >
              <n-space class="af-action-space" align="baseline" :wrap="isSearchForm">
                <!-- 自定义操作按钮 -->
                <slot name="formAction" :form-data="formValue" />

                <!-- 折叠/展开按钮 -->
                <button
                  v-if="showCollapseToggle && isSearchForm"
                  type="button"
                  class="af-collapse-text-trigger"
                  :title="isCollapsed ? '展开更多搜索条件' : '收起搜索条件'"
                  :aria-label="isCollapsed ? '展开更多搜索条件' : '收起搜索条件'"
                  @click="toggleCollapse"
                >
                  <n-icon aria-hidden="true">
                    <component :is="isCollapsed ? ChevronDownOutline : ChevronUpOutline" />
                  </n-icon>
                  <span>{{ isCollapsed ? '展开' : '收起' }}</span>
                </button>
                <n-button
                  v-else-if="showCollapseToggle"
                  class="af-collapse-toggle"
                  text
                  type="primary"
                  :title="isCollapsed ? '展开更多搜索条件' : '收起搜索条件'"
                  :aria-label="isCollapsed ? '展开更多搜索条件' : '收起搜索条件'"
                  @click="toggleCollapse"
                >
                  <span>{{ isCollapsed ? '展开' : '收起' }}</span>
                  <template #icon>
                    <n-icon>
                      <component :is="isCollapsed ? ChevronDownOutline : ChevronUpOutline" />
                    </n-icon>
                  </template>
                </n-button>
              </n-space>
            </n-gi>
          </template>
        </AiFormLayoutNodes>
      </div>
    </div>

    <!-- 表单操作按钮 -->
    <n-space v-if="showActions" justify="center" :style="{ marginTop: '24px' }">
      <n-button v-if="showSubmit" type="primary" :loading="submitLoading" @click="handleSubmit">
        {{ submitText }}
      </n-button>
      <n-button v-if="showReset" @click="handleReset">
        {{ resetText }}
      </n-button>
      <n-button v-if="showCancel" @click="handleCancel">
        {{ cancelText }}
      </n-button>
    </n-space>

    <n-modal
      v-model:show="actionModalVisible"
      preset="card"
      :title="actionModalTitle"
      :bordered="false"
      class="ai-form-action-modal"
      style="width: min(760px, 92vw)"
    >
      <AiForm
        v-if="actionModalSchema.length"
        v-model:value="actionModalValue"
        :schema="actionModalSchema"
        :label-placement="actionModalLayout.labelPlacement || labelPlacement"
        :label-width="actionModalLayout.labelWidth ?? labelWidth"
        :label-align="actionModalLayout.labelAlign || labelAlign"
        :size="actionModalLayout.size || size"
        :grid-cols="actionModalLayout.gridCols || actionModalLayout.gridColumns || gridCols"
        :x-gap="actionModalLayout.xGap || actionModalLayout.columnGap || xGap"
        :y-gap="actionModalLayout.yGap || actionModalLayout.rowGap || yGap"
        :show-feedback="actionModalLayout.showFeedback !== false"
        :show-actions="false"
        :context="actionModalContext"
        :form-assets="formAssets"
      />
      <n-empty v-else description="未找到可渲染的弹窗表单" />
    </n-modal>
  </n-form>
</template>

<script setup>
import { ChevronDownOutline, ChevronUpOutline } from '@vicons/ionicons5'
import { computed, getCurrentInstance, markRaw, nextTick, onBeforeUnmount, onMounted, provide, reactive, ref, useSlots, watch } from 'vue'
import { useRoute } from 'vue-router'
import { executeLowcodeQuerySource } from '@/api/lowcode-query-source'
import { isPageWidgetComponentKey } from '@/components/lowcode-builder/shared/page-widget-schema'
import { resolveRuntimeControl } from '@/components/lowcode-builder/shared/runtime-rules'
import { scan as scanCollaborationCode } from '@/utils/collaboration-runtime'
import { createArrayPermissionMap, createFieldPermissionMap } from '@/utils/field-permissions'
import { normalizeRulePattern, normalizeValidationRules } from '@/utils/validation-presets'
import { resolveRuntimeDefaultValue } from '@/views/app-center/components/designer/forge-form-designer/field-default-value'
import AiFormLayoutNodes from './AiFormLayoutNodes.vue'
import { appendSelectionLabelContextDefaults, buildContextDefaultsPatch } from './data-source-binding-runtime'
import { createFieldEventRuntime } from './field-event-runtime'
import { isInputLikeFieldType, isNumberFieldType } from './field-type-utils'
import { keepChildInHorizontalView, scrollElementIntoScroller } from './form-section-scroll'

const props = defineProps({
  // 表单配置 schema
  schema: {
    type: Array,
    default: () => [],
  },
  // 表单数据 (v-model)
  value: {
    type: Object,
    default: () => ({}),
  },
  // 上下文数据，传递给字段的回调函数
  context: {
    type: Object,
    default: () => ({}),
  },
  // 表单布局
  labelPlacement: {
    type: String,
    default: 'left', // 'left' | 'top'
  },
  labelWidth: {
    type: [String, Number],
    default: 120,
  },
  labelAlign: {
    type: String,
    default: 'right',
    validator: value => ['left', 'right'].includes(value),
  },
  // 表单尺寸
  size: {
    type: String,
    default: 'medium', // 'small' | 'medium' | 'large'
  },
  // 是否隐藏顶部分组导航（分组≥3时默认显示，可用此关闭）
  hideSectionNav: {
    type: Boolean,
    default: false,
  },
  // 栅格布局
  gridCols: {
    type: Number,
    default: 1,
  },
  xGap: {
    type: Number,
    default: 12,
  },
  yGap: {
    type: Number,
    default: 0,
  },
  // 操作按钮
  showActions: {
    type: Boolean,
    default: true,
  },
  showSubmit: {
    type: Boolean,
    default: true,
  },
  submitLoading: {
    type: Boolean,
    default: false,
  },
  showReset: {
    type: Boolean,
    default: true,
  },
  showCancel: {
    type: Boolean,
    default: false,
  },
  submitText: {
    type: String,
    default: '提交',
  },
  resetText: {
    type: String,
    default: '重置',
  },
  cancelText: {
    type: String,
    default: '取消',
  },
  // 是否启用折叠功能
  enableCollapse: {
    type: Boolean,
    default: false,
  },
  // 最大显示字段数（超过时显示折叠按钮）
  maxVisibleFields: {
    type: Number,
    default: 6,
  },
  // 是否显示验证反馈（默认显示）
  showFeedback: {
    type: Boolean,
    default: true,
  },
  formAssets: {
    type: Array,
    default: () => [],
  },
  fieldPermissions: {
    type: [Array, String, Object],
    default: () => [],
  },
  fieldEvents: {
    type: Array,
    default: () => [],
  },
  fieldEventLoadToken: {
    type: [String, Number],
    default: '',
  },
  // 表单初始化配置（数据源统一架构 P0）：
  // contextDefaults 把 Session / URL 参数填到字段（零请求），recordLoad 在 AiCrudPage 层接管存量加载
  formInit: {
    type: Object,
    default: null,
  },
  // 设计器预览模式：保留空布局容器（刚拖入、尚未放置字段的栅格/卡片/标签页等），
  // 默认 false 维持运行态语义——发布后的表单里空容器不渲染。
  keepEmptyLayoutNodes: {
    type: Boolean,
    default: false,
  },
  // 整表只读（详情态由 AiCrudPage :readonly="isDetailMode" 传入）
  readonly: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['update:value', 'submit', 'reset', 'cancel', 'nodeAction', 'fieldEvent'])
const slots = useSlots()
const route = useRoute()
const aiFormComponent = markRaw(getCurrentInstance()?.type)

const formRef = ref(null)
const sectionNavRef = ref(null)
const formValue = ref({})
const isCollapsed = ref(true)
const activeSectionId = ref('')
const actionModalVisible = ref(false)
const actionModalTitle = ref('业务弹窗')
const actionModalSchema = ref([])
const actionModalValue = ref({})
const actionModalLayout = ref({})
const fieldValidators = new Map()

const resolvedFieldPermissions = computed(() => {
  if (props.fieldPermissions && (
    (Array.isArray(props.fieldPermissions) && props.fieldPermissions.length)
    || (!Array.isArray(props.fieldPermissions) && props.fieldPermissions)
  )) {
    return props.fieldPermissions
  }
  return props.context?.fieldPermissions || []
})
const fieldPermissionMap = computed(() => createFieldPermissionMap(resolvedFieldPermissions.value))
const arrayPermissionMap = computed(() => createArrayPermissionMap(resolvedFieldPermissions.value))
const hasExplicitFieldPermissions = computed(() => fieldPermissionMap.value.size > 0 || arrayPermissionMap.value.size > 0)

// 初始化表单数据。
// 禁止 deep watch：父级 formData 任意嵌套变更都会把本地 formValue 整表覆盖，
// 下拉「选中后回填」刚写入的映射字段会在入库前被冲掉。
let suppressPropsSync = false
watch(() => props.value, (newVal) => {
  const incoming = newVal && typeof newVal === 'object' ? newVal : {}
  if (suppressPropsSync) {
    // 本地 patch 触发的回声：以本地为准合并，避免父级尚未带上映射键时把回填冲掉
    formValue.value = {
      ...incoming,
      ...formValue.value,
    }
    suppressPropsSync = false
    return
  }
  formValue.value = { ...incoming }
}, { immediate: true })

function buildFormRuleContext() {
  return {
    ...props.context,
    record: formValue.value,
    row: props.context?.currentRow || props.context?.row || formValue.value,
    formData: formValue.value,
    data: formValue.value,
    route: {
      query: route.query || {},
      params: route.params || {},
      path: route.path,
      fullPath: route.fullPath,
      name: route.name,
    },
  }
}

function isFieldVisible(field) {
  const control = resolveRuntimeControl(field || {}, buildFormRuleContext())
  if (control.visible === false)
    return false
  if (typeof field.vIf === 'function') {
    return field.vIf(formValue.value, props.context)
  }

  if (typeof field.vIf === 'boolean') {
    return field.vIf
  }

  return true
}

const permissionAppliedSchema = computed(() => applyFieldPermissionsToNodes(props.schema))
const conditionVisibleSchema = computed(() => filterVisibleNodes(permissionAppliedSchema.value))

const allFieldSchema = computed(() => flattenFieldNodes(permissionAppliedSchema.value))
const visibleFieldSchema = computed(() => flattenFieldNodes(conditionVisibleSchema.value))
const allFieldNames = computed(() => allFieldSchema.value.map(field => field?.field).filter(Boolean))
const resolvedFieldEvents = computed(() => (
  Array.isArray(props.fieldEvents) && props.fieldEvents.length
    ? props.fieldEvents
    : (Array.isArray(props.context?.fieldEvents) ? props.context.fieldEvents : [])
))
const resolvedFieldEventLoadToken = computed(() => props.fieldEventLoadToken || props.context?.fieldEventLoadToken || '')
const resolvedFormInitConfig = computed(() => {
  if (props.formInit && typeof props.formInit === 'object' && Object.keys(props.formInit).length)
    return props.formInit
  const fromContext = props.context?.formInit
  return fromContext && typeof fromContext === 'object' ? fromContext : null
})
/** 字段静态默认值表：用于判断字段当前值是否仍是组件默认值（可被初始化默认值覆盖） */
const fieldStaticDefaults = computed(() => allFieldSchema.value.reduce((map, field) => {
  if (field?.field && field.defaultValue !== undefined && field.defaultValue !== null) {
    map[field.field] = resolveRuntimeDefaultValue(
      field.defaultValue,
      field.type || field.componentType || field.componentKey,
    )
  }
  return map
}, {}))
const fieldEventStates = reactive({})
let formMounted = false
let initialFormLoadDispatched = false
let fieldEventRuntime = null

function resolveRuntimeRequired(field = {}) {
  const control = resolveRuntimeControl(field || {}, buildFormRuleContext())
  if (control.required !== undefined)
    return control.required === true
  return field.required === true
}

function stripRequiredRules(fieldRules) {
  const rules = Array.isArray(fieldRules) ? fieldRules : [fieldRules]
  const next = rules.filter(rule => !(rule?.required === true || rule?.__required === true))
  if (!next.length)
    return Array.isArray(fieldRules) ? [] : undefined
  return Array.isArray(fieldRules) ? next : next[0]
}

// 生成表单验证规则。条件规则里的「必填」必须进入 Naive rules，
// 否则界面会画出星号，提交却仍按 schema 静态 required 放行或拦截。
const formRules = computed(() => {
  const rules = {}
  visibleFieldSchema.value.forEach((field) => {
    const staticallyNormalized = normalizeFieldValidationState(field)
    const normalizedField = {
      ...staticallyNormalized,
      required: resolveRuntimeRequired(staticallyNormalized),
    }
    const fieldRules = collectRuntimeFieldRules(normalizedField)
    if (fieldRules.length) {
      const normalizedRules = normalizeFieldRules(normalizedField, fieldRules)
      const nextRules = normalizedField.required
        ? withRequiredRule(normalizedField, normalizedRules)
        : stripRequiredRules(normalizedRules)
      if (Array.isArray(nextRules) ? nextRules.length : nextRules)
        rules[normalizedField.field] = nextRules
    }
    else if (normalizedField.required) {
      rules[normalizedField.field] = buildRequiredRule(normalizedField)
    }
  })
  return rules
})

function normalizeFieldValidationState(field = {}) {
  const validation = field.validation || field.props?.validation || {}
  if (!validation.required)
    return field
  return {
    ...field,
    required: true,
    requiredMessage: field.requiredMessage || validation.requiredMessage,
  }
}

function collectRuntimeFieldRules(field = {}) {
  const rules = []
  if (field.rules)
    rules.push(...(Array.isArray(field.rules) ? field.rules : [field.rules]))
  const validation = field.validation || field.props?.validation || {}
  rules.push(...normalizeValidationRules(validation))
  return rules.filter(Boolean)
}

function buildRequiredRule(field) {
  const isNumericType = isNumberFieldType(field.type)
  const isDateType = isDateLikeType(field.type)
  const isSelectionType = isSelectionLikeType(field.type)
  const isSwitchType = isSwitchLikeType(field.type)
  const rule = {
    key: field.field,
    required: true,
    message: field.requiredMessage || `请${isInputLikeFieldType(field.type) ? '输入' : '选择'}${field.label}`,
    trigger: field.trigger || (isNumericType || isDateType || isSelectionType || isSwitchType ? 'change' : ['blur', 'change']),
  }
  // number/date/treeSelect/switch 等需要自定义 validator：
  // - 0、数字 ID、数组等有效值不能被误判为空
  // - switch 存 0/1 时不能再用 type:boolean 的默认 required 文案误报「不能为空」
  if (isNumericType || isDateType || isSelectionType || isSwitchType) {
    rule.validator = (_rule, value) => {
      if (!hasFormValue(value, field.type))
        return new Error(rule.message)
      return true
    }
    rule.__required = true
    delete rule.required
  }
  return rule
}

function withRequiredRule(field, fieldRules) {
  if (!field.required)
    return fieldRules
  const rules = Array.isArray(fieldRules) ? fieldRules : [fieldRules]
  const hasRequired = rules.some(rule => rule?.required === true || rule?.__required === true)
  if (hasRequired)
    return fieldRules
  const next = [...rules, buildRequiredRule(field)]
  return Array.isArray(fieldRules) ? next : next
}

function isDateLikeType(type) {
  return ['date', 'datetime', 'daterange', 'datetimerange', 'month', 'year', 'time', 'timerange'].includes(type)
}

function isSwitchLikeType(type) {
  return String(type || '').toLowerCase() === 'switch'
}

function isSelectionLikeType(type) {
  const normalizedType = normalizeSelectionType(type)
  return [
    'select',
    'dictSelect',
    'radio',
    'checkbox',
    'cascader',
    'treeSelect',
    'orgTreeSelect',
    'regionTreeSelect',
    'userSelect',
    'transfer',
    'upload',
    'imageUpload',
    'fileUpload',
    'array',
  ].includes(normalizedType)
}

function normalizeSelectionType(type) {
  const value = String(type || '')
  if (['orgSelect', 'organizationSelect', 'departmentSelect', 'departmentTreeSelect', 'deptSelect', 'deptTreeSelect', 'elTreeSelect', 'orgName', 'deptName', 'forgeOrgTreeSelect'].includes(value))
    return 'orgTreeSelect'
  if (['userPicker', 'user', 'userName', 'sysUserSelect', 'forgeUserSelect'].includes(value))
    return 'userSelect'
  return value
}

function hasFormValue(value, fieldType = '') {
  if (isSwitchLikeType(fieldType))
    return value !== null && value !== undefined && value !== ''
  if (Array.isArray(value))
    return value.length > 0 && value.every(item => item !== null && item !== undefined && item !== '')
  return value !== null && value !== undefined && value !== ''
}

function normalizeFieldRules(field, fieldRules) {
  const rules = Array.isArray(fieldRules) ? fieldRules : [fieldRules]
  const needsCustomEmptyValidator = isDateLikeType(field.type)
    || isSelectionLikeType(field.type)
    || isNumberFieldType(field.type)
    || isSwitchLikeType(field.type)

  const normalizedRules = rules.map((sourceRule) => {
    const withKeyRule = normalizeRulePattern({ ...(sourceRule || {}), key: sourceRule?.key || field.field })
    // switch 存 0/1，丢掉 boolean 类型声明，否则 async-validator 类型失败也会复用「不能为空」文案
    if (isSwitchLikeType(field.type) && String(withKeyRule.type || '').toLowerCase() === 'boolean')
      delete withKeyRule.type
    if (!needsCustomEmptyValidator || !sourceRule?.required || sourceRule.validator)
      return withKeyRule
    const rule = withKeyRule
    rule.validator = (_rule, value) => {
      if (!hasFormValue(value, field.type))
        return new Error(rule.message || field.requiredMessage || `请选择${field.label}`)
      return true
    }
    rule.trigger = rule.trigger || 'change'
    rule.__required = true
    delete rule.required
    return rule
  })

  return Array.isArray(fieldRules) ? normalizedRules : normalizedRules[0]
}

// 可见的表单字段
const visibleSchema = computed(() => {
  let fields = conditionVisibleSchema.value

  if (!hasLayoutNodes(fields))
    fields = removeEmptyDividers(fields)

  // 应用折叠逻辑
  if (props.enableCollapse && !hasLayoutNodes(fields) && fields.length > props.maxVisibleFields) {
    fields = isCollapsed.value
      ? fields.slice(0, props.maxVisibleFields)
      : fields
  }

  return applySectionNavMarkers(applyShowFeedback(fields))
})

const formReadonly = computed(() => props.readonly === true
  || props.context?.formReadonly === true
  || props.context?.isDetail === true
  || props.context?.modalStatus === 'detail')
provide('aiFormReadonly', formReadonly)

const itemContext = computed(() => ({
  ...props.context,
  row: props.context?.currentRow || props.context?.row || formValue.value,
  record: formValue.value,
  formData: formValue.value,
  data: formValue.value,
  // 显式 prop 优先；详情上下文（isDetail / modalStatus）作为兜底
  formReadonly: formReadonly.value,
  route: {
    query: route.query || {},
    params: route.params || {},
    path: route.path,
    fullPath: route.fullPath,
    name: route.name,
  },
  schema: visibleFieldSchema.value,
  allSchema: allFieldSchema.value,
  formAssets: resolveFormAssets(),
  aiFormComponent,
  fieldPermissions: props.fieldPermissions,
  hasExplicitFieldPermissions: hasExplicitFieldPermissions.value,
  registerFieldValidator,
  unregisterFieldValidator,
  patchFormData,
  scanField,
  dispatchFieldEvent,
  getFieldEventState,
  getFieldEventRules: (trigger, field) => fieldEventRuntime?.getRules(trigger, field) || [],
  hasFieldEvent: (trigger, field) => fieldEventRuntime?.hasRule(trigger, field) === true,
  // 设计器 __events（blur/change）与 fieldEvents（查询回填）分流；blur 由 AiFormItem focusout 触发
  runComponentInteractionEvents,
  hasComponentInteractionEvent,
}))

fieldEventRuntime = createFieldEventRuntime({
  rules: resolvedFieldEvents.value,
  fields: allFieldNames.value,
  execute: (payload, config) => executeLowcodeQuerySource(payload, config),
  getFormData: () => formValue.value,
  getContext: () => itemContext.value,
  getRouteQuery: () => route.query || {},
  applyPatch: patchFormData,
  onStateChange: handleFieldEventStateChange,
  onNotify: handleFieldEventNotify,
})

const actionModalContext = computed(() => ({
  ...itemContext.value,
  fieldEvents: [],
  fieldEventLoadToken: '',
}))

watch([resolvedFieldEvents, allFieldNames], ([rules, fields]) => {
  fieldEventRuntime.setRules(rules, fields)
  if (formMounted && !initialFormLoadDispatched && fieldEventRuntime.hasRule('FORM_LOAD'))
    dispatchInitialFormLoad()
}, { immediate: true, deep: true })

watch(resolvedFieldEventLoadToken, (nextToken, previousToken) => {
  if (!formMounted || nextToken === previousToken)
    return
  fieldEventRuntime.setRules(resolvedFieldEvents.value, allFieldNames.value)
  dispatchInitialFormLoad(true)
})

onMounted(() => {
  formMounted = true
  dispatchInitialFormLoad()
  remeasureAutoLabelWidth()
})

onBeforeUnmount(() => {
  formMounted = false
  fieldEventRuntime.dispose()
})

const showCollapseToggle = computed(() => props.enableCollapse && visibleFieldSchema.value.length > props.maxVisibleFields)
const sectionNavItems = computed(() => collectSectionNavItems(visibleSchema.value))
const showSectionNav = computed(() => !props.hideSectionNav && sectionNavItems.value.length >= 3)
const hasInlineActions = computed(() => !!slots.formAction || showCollapseToggle.value)
const isSearchForm = computed(() => props.context?.isSearch === true)
const actionCellSpan = computed(() => {
  const cols = Math.max(1, Number(props.gridCols) || 1)

  if (hasLayoutNodes(visibleSchema.value))
    return cols

  const usedCols = visibleSchema.value.reduce((total, node) => {
    const span = Math.max(1, Math.min(cols, Number(node?.span || 1)))
    return total + span
  }, 0)
  const remainder = usedCols % cols
  return remainder === 0 ? cols : cols - remainder
})

watch(sectionNavItems, (items) => {
  if (!items.length) {
    activeSectionId.value = ''
    return
  }
  if (!items.some(item => item.id === activeSectionId.value))
    activeSectionId.value = items[0].id
}, { immediate: true })

// 字段值变化
async function handleFieldChange(field, value) {
  formValue.value = {
    ...formValue.value,
    [field]: value,
  }
  emit('update:value', { ...formValue.value })

  // 触发字段变化事件
  const fieldConfig = allFieldSchema.value.find(f => f.field === field)
  if (fieldConfig?.onChange) {
    await fieldConfig.onChange({
      value,
      field: fieldConfig,
      formData: formValue.value,
      // 优先带上表单运行时 context（含 patchFormData），便于名称联动自动编码
      context: itemContext.value || props.context,
    })
    formValue.value = { ...formValue.value }
    emit('update:value', { ...formValue.value })
  }

  // 设计器字段交互 __events（change）：setValue / clearValue / openModal 等
  runComponentInteractionEvents('change', field, value)
  await dispatchFieldEvent('CHANGE', field)
  await validateChangedField(field)
}

async function dispatchInitialFormLoad(force = false) {
  if (!force && initialFormLoadDispatched)
    return
  if (!isFieldEventSessionReady())
    return

  // 表单初始化第一步：先落 Session / URL 默认值（零请求），
  // 再执行 FORM_LOAD 自动查询——查询回填的优先级天然高于初始化默认值。
  // 值合并规则：存量记录值 > 查询回填值 > 初始化默认值 > 静态默认值。
  if (resolvedFormInitConfig.value && hasEnabledContextDefaults()) {
    initialFormLoadDispatched = true
    await nextTick()
    applyFormInitContextDefaults()
  }

  if (!fieldEventRuntime.hasRule('FORM_LOAD'))
    return
  initialFormLoadDispatched = true
  await nextTick()
  await fieldEventRuntime.dispatch('FORM_LOAD')
}

function hasEnabledContextDefaults() {
  const defaults = resolvedFormInitConfig.value?.contextDefaults
  return Array.isArray(defaults) && defaults.some(item => item && item.enabled !== false)
}

function applyFormInitContextDefaults() {
  const runtime = {
    formData: formValue.value,
    context: itemContext.value,
    routeQuery: route.query || {},
    fieldStaticDefaults: fieldStaticDefaults.value,
    fields: allFieldSchema.value,
  }
  const patch = buildContextDefaultsPatch(resolvedFormInitConfig.value, runtime)
  // 选择器默认值补 label 伴随字段：currentUser.userId 填入人员选择器时
  // 同步把 currentUser.realName 写入 xxxName / labelValueField，避免只显示数字 ID。
  appendSelectionLabelContextDefaults(patch, resolvedFormInitConfig.value, runtime)
  if (Object.keys(patch).length)
    patchFormData(patch)
}

function isFieldEventSessionReady() {
  if (!Object.prototype.hasOwnProperty.call(props.context || {}, 'modalStatus'))
    return true
  return Boolean(props.context?.modalStatus) || Boolean(resolvedFieldEventLoadToken.value)
}

/**
 * label-width='auto' 时，naive-ui 在每个 FormItem 挂载瞬间测量 label 宽度取 max 作为整列宽度，
 * 之后不再重测。首屏字体/图标异步加载或 label 插槽内容晚渲染时，初始测量值偏小，
 * 会出现 label 不对齐、随便输入后布局恢复的现象。字体就绪后主动触发全量重测修正列宽。
 */
async function remeasureAutoLabelWidth() {
  if (String(props.labelWidth) !== 'auto')
    return
  await nextTick()
  try {
    await document.fonts?.ready
  }
  catch {
    // 字体 API 不可用时直接重测，不阻断
  }
  await nextTick()
  formRef.value?.invalidateLabelWidth?.()
  // Form 级重测同样会清空字段级固定 labelWidth 的 DOM 宽度（见 AiFormItem.restoreFixedLabelWidth 注释），
  // 重测后按 schema 写回，避免固定宽度 label 塌缩。
  await nextTick()
  restoreFixedLabelWidths()
}

/**
 * 恢复所有字段级固定 labelWidth 的 label 元素宽度。
 *
 * AiForm 内的 n-form-item 由 AiFormItem 渲染并带 data-ai-field 标记，
 * 按 allFieldSchema 中的 labelWidth 配置写回 inline width。
 */
function restoreFixedLabelWidths() {
  const rootEl = formRef.value?.$el
  if (!rootEl)
    return
  const labelWidthMap = new Map(
    allFieldSchema.value
      .filter(field => field?.field)
      .map(field => [String(field.field), field.labelWidth]),
  )
  rootEl.querySelectorAll('.n-form-item[data-ai-field]').forEach((el) => {
    const labelWidth = labelWidthMap.get(el.dataset.aiField)
    if (labelWidth === undefined || labelWidth === null || labelWidth === '' || labelWidth === 'auto')
      return
    const labelEl = el.querySelector(':scope > .n-form-item-label')
    if (labelEl)
      labelEl.style.width = typeof labelWidth === 'number' ? `${labelWidth}px` : String(labelWidth)
  })
}

function scanField(field) {
  const scanOptions = props.context?.scanOptions && typeof props.context.scanOptions === 'object'
    ? props.context.scanOptions
    : {}
  const fieldScanOptions = field?.props && typeof field.props === 'object'
    ? {
        timeoutMs: field.props.timeoutMs,
        formats: field.props.formats,
      }
    : {}
  return scanCollaborationCode({
    ...scanOptions,
    ...fieldScanOptions,
    scanner: typeof props.context?.scanScanner === 'function' ? props.context.scanScanner : scanOptions.scanner,
    field,
  })
}

function dispatchFieldEvent(trigger, field, runtime = {}) {
  return fieldEventRuntime.dispatch(trigger, field, runtime)
}

function getFieldEventState(field) {
  return fieldEventStates[field] || { status: 'idle', loading: false, message: '' }
}

function handleFieldEventStateChange(state) {
  if (state.field)
    fieldEventStates[state.field] = state
  emit('fieldEvent', state)
}

function handleFieldEventNotify({ message, type }) {
  if (typeof window === 'undefined' || !message)
    return
  // 必须在 window.$message 对象上直接调用：class 原型方法脱离对象调用会丢失 this（showMessage 报 undefined）
  window.$message?.[type]?.(message)
}

async function validateChangedField(field) {
  if (!field || !formRules.value[field])
    return
  await nextTick()
  try {
    await formRef.value?.validate(undefined, rule => rule?.key === field)
  }
  catch {
    // 单字段重验只用于同步清理或刷新提示，不阻断用户继续填写。
  }
}

function patchFormData(patch = {}) {
  const next = {
    ...formValue.value,
  }
  Object.entries(patch).forEach(([key, value]) => {
    if (value === undefined)
      delete next[key]
    else
      next[key] = value
  })
  // 标记下一次 props 回声合并保留本地键（映射目标 / xxxName）
  suppressPropsSync = true
  formValue.value = next
  emit('update:value', { ...formValue.value })
}

function resolveInteractionTargetField(targetId = '') {
  const key = String(targetId || '').trim()
  if (!key)
    return ''
  const byField = allFieldSchema.value.find(item => item?.field === key || item?.prop === key)
  if (byField?.field)
    return byField.field
  const byId = allFieldSchema.value.find(item => item?.id === key)
  if (byId?.field)
    return byId.field
  // 目标不在当前表单 schema 内时不写入，避免查询区/弹窗把无关字段带进提交或搜索参数
  return ''
}

function matchInteractionWhenValue(event = {}, currentValue) {
  if (event.whenValue === undefined || event.whenValue === null || event.whenValue === '')
    return true
  return String(currentValue) === String(event.whenValue)
}

function coerceFieldEventsList(events) {
  if (Array.isArray(events))
    return events
  // 设计器偶发把数组存成 {0: evt}；空对象条目无 action，运行时直接跳过
  if (events && typeof events === 'object')
    return Object.values(events)
  return []
}

function collectFieldInteractionEvents(field = '') {
  const fieldConfig = allFieldSchema.value.find(item => item?.field === field)
  if (!fieldConfig)
    return []
  const fromProps = coerceFieldEventsList(fieldConfig.props?.__events)
  if (fromProps.length)
    return fromProps
  return coerceFieldEventsList(fieldConfig.__events)
}

/** 运行设计器组件交互规则（非 showHide/enableDisable，那两类已投影到 runtimeRules） */
function runComponentInteractionEvents(trigger = 'change', field = '', value) {
  const events = collectFieldInteractionEvents(field)
  if (!events.length)
    return
  const currentValue = value === undefined ? formValue.value?.[field] : value
  events
    .filter(event => event && event.enabled !== false)
    .filter(event => String(event.trigger || 'change') === String(trigger))
    .filter(event => ['setValue', 'clearValue', 'openModal', 'apiRequest', 'message'].includes(String(event.action || '')))
    .filter(event => matchInteractionWhenValue(event, currentValue))
    .forEach(event => handleNodeAction({
      node: allFieldSchema.value.find(item => item?.field === field),
      event,
      action: event.action,
    }))
}

function hasComponentInteractionEvent(trigger = 'change', field = '') {
  return collectFieldInteractionEvents(field).some((event) => {
    if (!event || event.enabled === false)
      return false
    if (!['setValue', 'clearValue', 'openModal', 'apiRequest', 'message'].includes(String(event.action || '')))
      return false
    return String(event.trigger || 'change') === String(trigger)
  })
}

function handleNodeAction(payload = {}) {
  emit('nodeAction', payload)
  const event = payload.event || {}
  const action = String(event.action || payload.action || '').trim()
  if (action === 'message') {
    const text = String(event.message || event.content || event.description || event.value || '').trim()
    if (text)
      handleFieldEventNotify({ message: text, type: event.messageType || 'info' })
    return
  }
  // 查询区只负责筛选条件，禁止 setValue/clearValue/openModal 把业务字段写进 searchParams
  if (isSearchForm.value && ['setValue', 'clearValue', 'openModal'].includes(action))
    return
  if (action === 'setValue' && event.targetId) {
    const targetField = resolveInteractionTargetField(event.targetId)
    if (targetField)
      patchFormData({ [targetField]: event.value ?? event.targetValue ?? '' })
    return
  }
  if (action === 'clearValue' && event.targetId) {
    const targetField = resolveInteractionTargetField(event.targetId)
    if (targetField)
      patchFormData({ [targetField]: null })
    return
  }
  if (action !== 'openModal')
    return
  const asset = findFormAsset(event.modalFormKey)
  actionModalTitle.value = event.modalTitle || asset?.formName || '业务弹窗'
  actionModalLayout.value = asset?.schema?.layout || {}
  actionModalSchema.value = buildActionModalSchema(asset?.schema)
  actionModalValue.value = buildDefaultModalValue(actionModalSchema.value)
  actionModalVisible.value = true
}

function resolveFormAssets() {
  const contextAssets = Array.isArray(props.context?.formAssets) ? props.context.formAssets : []
  return props.formAssets.length ? props.formAssets : contextAssets
}

function findFormAsset(formKey = '') {
  const assets = resolveFormAssets()
  if (!formKey || formKey === 'current')
    return null
  return assets.find(asset => asset?.formKey === formKey || asset?.schema?.formKey === formKey) || null
}

function buildActionModalSchema(schema = {}) {
  if (!schema)
    return []
  const components = Array.isArray(schema) ? schema : schema.components || []
  return components.map(normalizeDesignerComponentForRuntime).filter(Boolean)
}

function normalizeDesignerComponentForRuntime(component = {}) {
  if (!component || typeof component !== 'object')
    return null
  const componentKey = component.componentKey || component.type || 'input'
  const nodeType = resolveDesignerNodeType(componentKey)
  const children = Array.isArray(component.children)
    ? component.children.map(normalizeDesignerComponentForRuntime).filter(Boolean)
    : []
  const isWidget = isPageWidgetComponentKey(componentKey)
  const generation = component.props?.generation
  const generationEnabled = generation && typeof generation === 'object' && generation.enabled !== false
    && Boolean(generation.ruleCode || generation.codeRuleCode)
  const rawPlaceholder = String(component.props?.placeholder || component.placeholder || '').trim()
  const placeholderLooksManual = !rawPlaceholder
    || rawPlaceholder.startsWith('请填写')
    || rawPlaceholder.startsWith('请输入')
    || rawPlaceholder.startsWith('占位')
  // 自动编号字段新增态为空且只读；占位仍写「请输入」时客户会误判为坏了
  const runtimePlaceholder = generationEnabled && placeholderLooksManual
    ? '保存后自动生成'
    : (component.props?.placeholder || component.placeholder)
  const base = {
    ...component,
    ...(component.props || {}),
    componentKey,
    type: normalizeDesignerFieldType(componentKey),
    component: normalizeDesignerFieldType(componentKey),
    field: component.fieldBinding?.fieldCode || component.field || component.id,
    prop: component.fieldBinding?.fieldCode || component.field || component.id,
    label: component.label,
    span: component.layout?.span ?? component.span,
    required: Boolean(component.validation?.required),
    requiredMessage: component.validation?.requiredMessage,
    hidden: Boolean(component.visibility?.hidden),
    readonly: Boolean(component.visibility?.readonly || generationEnabled),
    disabled: Boolean(component.visibility?.readonly || generationEnabled || component.props?.disabled),
    placeholder: runtimePlaceholder,
    props: {
      ...(component.props || {}),
      placeholder: runtimePlaceholder,
      disabled: Boolean(component.visibility?.readonly || generationEnabled || component.props?.disabled),
      readonly: Boolean(component.visibility?.readonly || generationEnabled),
    },
    children,
    ...(isWidget ? { fieldBinding: { ...(component.fieldBinding || {}), mode: component.fieldBinding?.mode || 'virtual' } } : {}),
  }
  if (nodeType) {
    base.nodeType = nodeType
    if (nodeType !== 'field')
      delete base.field
  }
  if (Array.isArray(component.validation?.rules) && component.validation.rules.length)
    base.rules = component.validation.rules.map(rule => ({ ...rule }))
  return base
}

function resolveDesignerNodeType(componentKey = '') {
  if (['row', 'fcRow'].includes(componentKey))
    return 'row'
  if (componentKey === 'col')
    return 'col'
  if (['card', 'elCard'].includes(componentKey))
    return 'card'
  if (['tabs', 'elTabs'].includes(componentKey))
    return 'tabs'
  if (['tabPane', 'elTabPane'].includes(componentKey))
    return 'tabPane'
  if (['collapse', 'elCollapse'].includes(componentKey))
    return 'collapse'
  if (['collapseItem', 'elCollapseItem'].includes(componentKey))
    return 'collapseItem'
  if (['divider', 'elDivider', 'AiFormSectionTitle', 'aiFormSectionTitle', 'formSectionTitle', 'FormSectionTitle'].includes(componentKey))
    return 'divider'
  if (['title', 'fcTitle', 'groupTitle'].includes(componentKey))
    return 'groupTitle'
  if (['button', 'table', 'tableGrid'].includes(componentKey))
    return componentKey
  if (['AiCrudPage', 'aiCrudPage', 'crud', 'crudBlock'].includes(componentKey))
    return 'AiCrudPage'
  return ''
}

function normalizeDesignerFieldType(componentKey = '') {
  if (['inputNumber', 'integer', 'money'].includes(componentKey))
    return 'number'
  if (componentKey === 'colorPicker')
    return 'color'
  if (componentKey === 'upload')
    return 'fileUpload'
  return componentKey || 'input'
}

function buildDefaultModalValue(schema = []) {
  const result = {}
  flattenFieldNodes(schema).forEach((field) => {
    const raw = field.defaultValue ?? field.props?.defaultValue
    if (raw === undefined)
      result[field.field] = null
    else
      result[field.field] = resolveRuntimeDefaultValue(raw, field.type || field.componentType || field.componentKey)
  })
  return result
}

// 提交表单
async function handleSubmit() {
  try {
    await validateForm()
    emit('submit', { ...formValue.value })
  }
  catch (error) {
    console.warn('表单验证失败:', error)
  }
}

async function validateForm() {
  try {
    await formRef.value?.validate()
    for (const validate of fieldValidators.values())
      await validate?.()
    return true
  }
  catch (error) {
    await revealFirstValidationError(error)
    throw error
  }
}

function registerFieldValidator(field, validate) {
  if (field && typeof validate === 'function')
    fieldValidators.set(String(field), validate)
}

function unregisterFieldValidator(field) {
  if (field)
    fieldValidators.delete(String(field))
}

async function revealFirstValidationError(error) {
  const field = resolveFirstValidationField(error)
  if (props.enableCollapse && isCollapsed.value && field && !findFieldElement(field)) {
    isCollapsed.value = false
    await nextTick()
  }

  await nextTick()

  const target = field ? findFieldElement(field) : findFirstErrorElement()
  if (!target)
    return

  target.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' })
  target.classList.remove('ai-form-field-flash')
  void target.offsetWidth
  target.classList.add('ai-form-field-flash')

  window.setTimeout(() => {
    focusFirstControl(target)
  }, 260)
  window.setTimeout(() => {
    target.classList.remove('ai-form-field-flash')
  }, 3200)
}

function resolveFirstValidationField(error) {
  const errors = flattenValidationErrors(error)
  const first = errors.find(item => item && typeof item === 'object')
  const field = first?.field || first?.path || first?.key || first?.fullField
  return Array.isArray(field) ? field.join('.') : field ? String(field) : ''
}

function scrollToSection(sectionId) {
  const target = findSectionElement(sectionId)
  if (!target)
    return
  activeSectionId.value = sectionId
  // 在弹窗/抽屉的 overflow 容器里滚，避免 scrollIntoView 把分组条滚回顶部
  scrollElementIntoScroller(target, 4)
  keepChildInHorizontalView(sectionNavRef.value, sectionNavRef.value?.querySelector('.ai-form-section-nav__item.is-active'))
}

function flattenValidationErrors(source, result = []) {
  if (Array.isArray(source)) {
    source.forEach(item => flattenValidationErrors(item, result))
    return result
  }
  if (source && typeof source === 'object') {
    result.push(source)
    if (Array.isArray(source.errors))
      flattenValidationErrors(source.errors, result)
    if (Array.isArray(source.inner))
      flattenValidationErrors(source.inner, result)
    if (Array.isArray(source.children))
      flattenValidationErrors(source.children, result)
  }
  return result
}

function getFormElement() {
  return formRef.value?.$el || null
}

function findFieldElement(field) {
  const root = getFormElement()
  if (!root || !field)
    return null
  return Array.from(root.querySelectorAll('[data-ai-field]'))
    .find(element => element.getAttribute('data-ai-field') === String(field)) || null
}

function findSectionElement(sectionId) {
  const root = getFormElement()
  if (!root || !sectionId)
    return null
  return root.querySelector(`[data-ai-section="${sectionId}"]`)
}

function findFirstErrorElement() {
  const root = getFormElement()
  if (!root)
    return null
  const errorElement = root.querySelector('.n-form-item--error, .n-form-item--error-status, .n-form-item-feedback__line:not(:empty)')
  return errorElement?.closest?.('[data-ai-field]') || errorElement || null
}

function focusFirstControl(target) {
  const control = target.querySelector('input, textarea, button, [tabindex]:not([tabindex="-1"])')
  control?.focus?.({ preventScroll: true })
}

// 重置表单
function handleReset() {
  formRef.value?.restoreValidation()
  const resetData = {}
  allFieldSchema.value.forEach((field) => {
    const raw = field.defaultValue
    resetData[field.field] = raw === undefined || raw === null
      ? null
      : resolveRuntimeDefaultValue(raw, field.type || field.componentType || field.componentKey)
  })
  formValue.value = resetData
  emit('update:value', { ...resetData })
  emit('reset')
}

// 取消
function handleCancel() {
  emit('cancel')
}

// 切换折叠状态
function toggleCollapse() {
  isCollapsed.value = !isCollapsed.value
}

// 暴露方法给父组件
defineExpose({
  validate: validateForm,
  restoreValidation: () => formRef.value?.restoreValidation(),
  reset: handleReset,
  getFormData: () => ({ ...formValue.value }),
  dispatchFieldEvent,
  scrollToSection,
})

function applyFieldPermissionsToNodes(nodes = []) {
  return (Array.isArray(nodes) ? nodes : [])
    .map((node) => {
      if (!node || typeof node !== 'object')
        return null
      const children = Array.isArray(node.children)
        ? applyFieldPermissionsToNodes(node.children)
        : undefined
      const field = resolvePermissionField(node)
      if (!field) {
        return children
          ? { ...node, children }
          : node
      }
      const permission = fieldPermissionMap.value.get(field)
      const arrayPermission = node.type === 'array' ? arrayPermissionMap.value.get(field) : null
      if (arrayPermission?.readable === false)
        return null
      if (!permission)
        return children ? { ...node, children } : node
      if (permission.visible === false)
        return null
      return applyFieldPermission(node, permission, children)
    })
    .filter(Boolean)
}

function applyFieldPermission(node, permission, children) {
  const readonlyByPermission = permission.editable === false
  const required = readonlyByPermission ? false : (node.required === true || permission.required === true)
  const nextProps = {
    ...(node.props || {}),
  }
  if (readonlyByPermission) {
    nextProps.disabled = true
    nextProps.readonly = true
  }
  const next = {
    ...node,
    ...(children ? { children } : {}),
    required,
    readable: true,
    writable: readonlyByPermission ? false : node.writable,
    readonly: readonlyByPermission || node.readonly === true,
    disabled: readonlyByPermission || node.disabled === true,
    props: nextProps,
  }
  if (permission.required === true)
    next.requiredMessage = next.requiredMessage || `请填写${next.label || next.field || '该字段'}`
  return next
}

function resolvePermissionField(node = {}) {
  return String(node.field || node.prop || node.fieldCode || node.code || '').trim()
}

function filterVisibleNodes(nodes = []) {
  return (Array.isArray(nodes) ? nodes : [])
    .map((node) => {
      if (!node || typeof node !== 'object')
        return null
      if (isRuntimeLayoutNode(node)) {
        if (!isFieldVisible(node))
          return null
        const children = filterVisibleNodes(node.children || [])
        if (!children.length && !isStandaloneRuntimeLayoutNode(node) && !props.keepEmptyLayoutNodes)
          return null
        return {
          ...node,
          children,
        }
      }
      return isFieldVisible(node) ? node : null
    })
    .filter(Boolean)
}

function flattenFieldNodes(nodes = []) {
  const result = []
  const walk = (items = []) => {
    ;(Array.isArray(items) ? items : []).forEach((node) => {
      if (!node || typeof node !== 'object')
        return
      if (isRuntimeLayoutNode(node)) {
        walk(node.children || [])
        return
      }
      if (node.field)
        result.push(node)
    })
  }
  walk(nodes)
  return result
}

function isRuntimeLayoutNode(node = {}) {
  // widget 虚拟组件是叶子节点，交给 AiFormItem → PageWidgetRenderer 渲染，不算布局节点
  if (node.nodeType === 'widget')
    return false
  return node.nodeType && node.nodeType !== 'field'
}

function hasLayoutNodes(nodes = []) {
  return (Array.isArray(nodes) ? nodes : []).some(node => isRuntimeLayoutNode(node))
}

function removeEmptyDividers(fields = []) {
  const result = []
  for (let i = 0; i < fields.length; i += 1) {
    const field = fields[i]
    if (field.type !== 'divider') {
      result.push(field)
      continue
    }
    const hasNextField = fields.slice(i + 1).some(item => item.type !== 'divider')
    if (hasNextField)
      result.push(field)
  }
  return result
}

function applyShowFeedback(nodes = []) {
  return (Array.isArray(nodes) ? nodes : []).map((node) => {
    if (isRuntimeLayoutNode(node)) {
      return {
        ...node,
        children: applyShowFeedback(node.children || []),
      }
    }
    return {
      ...node,
      showFeedback: node.showFeedback ?? props.showFeedback,
    }
  })
}

function applySectionNavMarkers(nodes = []) {
  let sectionIndex = 0
  const walk = (items = []) => (Array.isArray(items) ? items : []).map((node) => {
    if (!node || typeof node !== 'object')
      return node
    if (isDividerNode(node)) {
      sectionIndex += 1
      return {
        ...node,
        __sectionId: node.__sectionId || `ai-form-section-${sectionIndex}`,
      }
    }
    if (isRuntimeLayoutNode(node)) {
      return {
        ...node,
        children: walk(node.children || []),
      }
    }
    return node
  })
  return walk(nodes)
}

function collectSectionNavItems(nodes = []) {
  const items = []
  const walk = (list = []) => {
    ;(Array.isArray(list) ? list : []).forEach((node) => {
      if (!node || typeof node !== 'object')
        return
      if (isDividerNode(node) && node.__sectionId) {
        items.push({
          id: node.__sectionId,
          label: node.label || node.props?.title || '分组信息',
        })
        return
      }
      if (isRuntimeLayoutNode(node))
        walk(node.children || [])
    })
  }
  walk(nodes)
  return items
}

function isDividerNode(node = {}) {
  return !isLegacyGroupTitleNode(node) && ['divider', 'elDivider', 'AiFormSectionTitle', 'aiFormSectionTitle', 'formSectionTitle', 'FormSectionTitle']
    .includes(node.type || node.nodeType || node.componentKey)
}

function isGroupTitleNode(node = {}) {
  return isLegacyGroupTitleNode(node) || ['title', 'fcTitle', 'sectionTitle', 'groupTitle', 'groupHeader', 'GroupHeader', 'titleBlock', 'section']
    .includes(node.type || node.nodeType || node.componentKey)
}

function isStandaloneRuntimeLayoutNode(node = {}) {
  return isDividerNode(node) || isGroupTitleNode(node) || isActionRuntimeNode(node) || isContainerLayoutNode(node)
}

function isContainerLayoutNode(node = {}) {
  const type = node.type || node.nodeType || node.componentKey || ''
  return ['row', 'fcRow', 'col', 'card', 'elCard', 'tabs', 'elTabs', 'collapse', 'elCollapse']
    .includes(type)
}

function isActionRuntimeNode(node = {}) {
  return ['button', 'table', 'AiCrudPage', 'aiCrudPage', 'crud', 'crudBlock', 'subTable', 'forgeSubTable', 'childTable']
    .includes(node.type || node.nodeType || node.componentKey)
}

function isLegacyGroupTitleNode(node = {}) {
  const props = node.props || {}
  return node.nodeType === 'divider'
    && !node.componentKey
    && Object.prototype.hasOwnProperty.call(props, 'description')
    && !Object.prototype.hasOwnProperty.call(props, 'title')
}
</script>

<style scoped>
.ai-form {
  min-width: 0;
}

/* 表单级 style.color 向下传到字段标签与控件 */
.ai-form :deep(.ai-form-item) {
  color: inherit;
}

.ai-form-body {
  min-width: 0;
}

.ai-form-body--with-nav {
  display: flex;
  flex-direction: column;
  gap: 0;
}

.ai-form-content {
  min-width: 0;
}

.ai-form-body--with-nav .ai-form-content :deep(.af-layout-grid > .n-gi:first-child .ai-form-section-title) {
  margin-top: 0;
}

.ai-form-section-nav {
  display: flex;
  gap: 0;
  min-width: 0;
  max-width: 100%;
  overflow-x: auto;
  overscroll-behavior: contain;
  scrollbar-width: none;
  margin: 0 0 2px;
  padding: 0;
  border-bottom: 1px solid var(--border-light, #eef0f4);
}

.ai-form-section-nav::-webkit-scrollbar {
  display: none;
}

.ai-form-section-nav__item {
  position: relative;
  flex: 0 0 auto;
  min-height: 28px;
  padding: 0 10px 6px;
  border: 0;
  border-radius: 0;
  background: transparent;
  color: var(--text-tertiary, #64748b);
  font-size: 13px;
  line-height: 22px;
  white-space: nowrap;
  cursor: pointer;
}

.ai-form-section-nav__item:hover {
  color: var(--primary-color, #165dff);
  background: transparent;
}

.ai-form-section-nav__item.is-active {
  color: var(--primary-color, #165dff);
  background: transparent;
  font-weight: 600;
}

.ai-form-section-nav__item.is-active::after {
  content: '';
  position: absolute;
  right: 10px;
  bottom: -1px;
  left: 10px;
  height: 2px;
  background: var(--primary-color, #165dff);
}

.ai-form-section-nav__item:focus-visible {
  outline: 2px solid color-mix(in srgb, var(--primary-color, #165dff) 42%, transparent);
  outline-offset: 2px;
}

.af-action-cell {
  display: flex;
  align-items: baseline;
  justify-content: flex-end;
  min-width: 0;
}

.af-action-space {
  max-width: 100%;
  justify-content: flex-end;
}

.af-action-cell--search {
  align-items: center;
}

.af-action-cell--search :deep(.n-space) {
  row-gap: 6px !important;
  column-gap: 6px !important;
}

.af-collapse-text-trigger {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 28px;
  padding: 0 2px;
  color: var(--primary-color);
  font: inherit;
  line-height: 1;
  background: transparent;
  border: 0;
  cursor: pointer;
}

.af-collapse-text-trigger:hover {
  color: var(--primary-color-hover, var(--primary-color));
  background: transparent;
}

.af-collapse-text-trigger:focus-visible {
  outline: 2px solid color-mix(in srgb, var(--primary-color) 42%, transparent);
  outline-offset: 2px;
}

:global(.dark) .ai-form-section-nav {
  border-bottom-color: var(--border-light, #2d2d30);
}

:global(.dark) .ai-form-section-nav__item {
  color: var(--text-tertiary, #94a3b8);
}

:global(.dark) .ai-form-section-nav__item:hover,
:global(.dark) .ai-form-section-nav__item.is-active {
  color: var(--primary-color, #94bfff);
}
</style>
