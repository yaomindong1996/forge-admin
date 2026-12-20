<template>
  <div class="api-config-page">
    <AiCrudPage
      ref="crudRef"
      api="/system/apiConfig"
      :api-config="{
        list: 'get@/system/apiConfig/page',
        detail: 'post@/system/apiConfig/getById',
        add: 'post@/system/apiConfig/add',
        update: 'post@/system/apiConfig/edit',
        delete: 'post@/system/apiConfig/removeBatch',
      }"
      :search-schema="searchSchema"
      :columns="tableColumns"
      :edit-schema="editSchema"
      row-key="id"
      :add-button-text="t('system.apiConfig.add')"
      :load-detail-on-edit="true"
      :edit-grid-cols="24"
      edit-label-placement="top"
      edit-label-align="left"
      :edit-x-gap="16"
      :edit-y-gap="8"
      edit-form-class="system-edit-form"
      edit-size="small"
      modal-width="960px"
      :before-render-detail="handleBeforeRenderDetail"
      :before-submit="handleBeforeSubmit"
    >
      <!-- 自定义工具栏 -->
      <template #toolbar>
        <n-button
          type="primary"
          :loading="registerLoading"
          @click="handleRegisterApiConfigs"
        >
          <template #icon>
            <i class="i-material-symbols:auto-awesome" />
          </template>
          {{ t('system.apiConfig.autoRegister') }}
        </n-button>
        <n-button
          type="warning"
          :loading="refreshLoading"
          @click="handleRefreshCache"
        >
          <template #icon>
            <i class="i-material-symbols:refresh" />
          </template>
          {{ t('system.apiConfig.refreshCache') }}
        </n-button>
      </template>
    </AiCrudPage>

    <!-- 查看详情弹窗 -->
    <n-modal
      v-model:show="detailVisible"
      :title="t('system.apiConfig.detailTitle')"
      preset="card"
      style="width: 800px"
      :mask-closable="false"
    >
      <div v-if="currentConfig" class="detail-content">
        <n-descriptions bordered :column="2">
          <n-descriptions-item label="ID">
            {{ currentConfig.id }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.name')">
            {{ currentConfig.apiName }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.code')">
            {{ currentConfig.apiCode }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.method')">
            <DictTag :options="reqMethodOptions" :value="currentConfig.reqMethod" size="small" />
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.path')" :span="2">
            {{ currentConfig.urlPath }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.version')">
            {{ currentConfig.apiVersion || '-' }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.module')">
            {{ currentConfig.moduleCode || '-' }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.serviceId')" :span="2">
            {{ currentConfig.serviceId || '-' }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.needAuthFull')">
            <DictTag :options="yesNoOptions" :value="String(currentConfig.authFlag)" size="small" />
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.needEncryptFull')">
            <DictTag :options="yesNoOptions" :value="String(currentConfig.encryptFlag)" size="small" />
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.tenantIsolateFull')">
            <DictTag :options="yesNoOptions" :value="String(currentConfig.tenantFlag)" size="small" />
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.rateLimitFull')">
            <DictTag :options="yesNoOptions" :value="String(currentConfig.limitFlag)" size="small" />
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.sensitiveFields')" :span="2">
            {{ currentConfig.sensitiveFields || '-' }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('common.status')">
            <DictTag :options="statusOptions" :value="String(currentConfig.status)" size="small" />
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.createTime')">
            {{ currentConfig.createTime }}
          </n-descriptions-item>
          <n-descriptions-item :label="t('system.apiConfig.remark')" :span="2">
            {{ currentConfig.remark || '-' }}
          </n-descriptions-item>
        </n-descriptions>
      </div>
      <template #footer>
        <n-space justify="end">
          <n-button @click="detailVisible = false">
            {{ t('common.close') }}
          </n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<script setup>
import { computed, h, ref } from 'vue'
import { AiCrudPage } from '@/components/ai-form'
import SystemTableCell from '@/components/common/SystemTableCell.vue'
import DictTag from '@/components/DictTag.vue'
import { useDict } from '@/composables'
import { request } from '@/utils'
import { createAutoCodeSync } from '@/utils/code-from-label'

defineOptions({ name: 'ApiConfig' })

const { dict } = useDict('sys_req_method', 'sys_yes_no', 'sys_normal_disable')
const apiCodeAuto = createAutoCodeSync({
  scene: 'apiCode',
  targetField: 'apiCode',
})

const reqMethodOptions = computed(() => dict.value.sys_req_method || [])
const yesNoOptions = computed(() => dict.value.sys_yes_no || [])
const statusOptions = computed(() => dict.value.sys_normal_disable || [])

const crudRef = ref(null)
const detailVisible = ref(false)
const currentConfig = ref(null)
const refreshLoading = ref(false)
const registerLoading = ref(false)

// 搜索表单配置
const searchSchema = computed(() => [
  {
    field: 'apiName',
    label: '接口名称',
    type: 'input',
    span: 8,
    props: {
      placeholder: '请输入接口名称',
    },
  },
  {
    field: 'apiCode',
    label: '接口编码',
    type: 'input',
    span: 8,
    props: {
      placeholder: '请输入接口编码',
    },
  },
  {
    field: 'reqMethod',
    label: '请求方式',
    type: 'select',
    span: 8,
    props: {
      placeholder: '请选择',
      options: reqMethodOptions.value,
      clearable: true,
    },
  },
  {
    field: 'urlPath',
    label: '请求路径',
    type: 'input',
    span: 8,
    props: {
      placeholder: '请输入请求路径',
    },
  },
  {
    field: 'moduleCode',
    label: '业务模块',
    type: 'input',
    span: 8,
    props: {
      placeholder: '请输入业务模块',
    },
  },
  {
    field: 'status',
    label: '状态',
    type: 'select',
    span: 8,
    props: {
      placeholder: t('system.apiConfig.statusPlaceholder'),
      options: statusOptions.value,
      clearable: true,
    },
  },
])

// 表格列配置
const tableColumns = computed(() => [
  {
    prop: 'apiName',
    label: '接口',
    minWidth: 190,
    render: row => h(SystemTableCell, {
      title: row.apiName,
      subtitle: row.apiCode,
      interactive: true,
      tooltip: `查看接口配置：${row.apiName || row.apiCode || '-'}`,
      onActivate: () => handleView(row),
    }),
  },
  {
    prop: 'reqMethod',
    label: '请求方式',
    width: 90,
    render: (row) => {
      return h(DictTag, {
        options: reqMethodOptions.value,
        value: row.reqMethod,
        size: 'small',
      })
    },
  },
  {
    prop: 'urlPath',
    label: '请求路径',
    width: 250,
    showOverflowTooltip: true,
  },
  {
    prop: 'apiVersion',
    label: '版本号',
    width: 90,
  },
  {
    prop: 'moduleCode',
    label: '业务模块',
    width: 100,
  },
  {
    prop: 'serviceId',
    label: '微服务ID',
    width: 120,
    showOverflowTooltip: true,
  },
  {
    prop: 'authFlag',
    label: '需认证',
    width: 80,
    render: (row) => {
      return h(DictTag, {
        options: yesNoOptions.value,
        value: String(row.authFlag),
        size: 'small',
      })
    },
  },
  {
    prop: 'encryptFlag',
    label: '需加解密',
    width: 90,
    render: (row) => {
      return h(DictTag, {
        options: yesNoOptions.value,
        value: String(row.encryptFlag),
        size: 'small',
      })
    },
  },
  {
    prop: 'tenantFlag',
    label: '租户隔离',
    width: 90,
    render: (row) => {
      return h(DictTag, {
        options: yesNoOptions.value,
        value: String(row.tenantFlag),
        size: 'small',
      })
    },
  },
  {
    prop: 'limitFlag',
    label: '限流',
    width: 80,
    render: (row) => {
      return h(DictTag, {
        options: yesNoOptions.value,
        value: String(row.limitFlag),
        size: 'small',
      })
    },
  },
  {
    prop: 'status',
    label: '状态',
    width: 80,
    render: (row) => {
      return h(DictTag, {
        options: statusOptions.value,
        value: String(row.status),
        size: 'small',
      })
    },
  },
  {
    prop: 'createTime',
    label: '创建时间',
    width: 160,
  },
  {
    prop: 'action',
    label: '操作',
    width: 140,
    fixed: 'right',
    actions: [
      { label: '查看', key: 'view', type: 'primary', onClick: handleView },
      { label: '编辑', key: 'edit', type: 'primary', onClick: handleEdit },
      { label: '删除', key: 'delete', type: 'error', onClick: handleDelete },
    ],
  },
])

// 编辑表单配置
const editSchema = computed(() => [
  {
    type: 'divider',
    label: '基础信息',
    props: {
      titlePlacement: 'left',
    },
    span: 24,
  },
  {
    field: 'apiName',
    label: '接口名称',
    type: 'input',
    span: 8,
    rules: [{ required: true, message: '请输入接口名称', trigger: 'blur' }],
    props: {
      placeholder: '请输入接口名称，如：查询用户信息',
    },
    onChange: apiCodeAuto.onSourceChange,
  },
  {
    field: 'apiCode',
    label: '接口编码',
    type: 'input',
    span: 8,
    rules: [{ required: true, message: '请输入接口编码', trigger: 'blur' }],
    labelTip: '根据名称自动生成，可手动修改',
    props: {
      placeholder: '自动生成，如：user:info:query',
    },
    onChange: apiCodeAuto.onTargetChange,
  },
  {
    field: 'reqMethod',
    label: '请求方式',
    type: 'select',
    span: 8,
    rules: [{ required: true, message: '请选择请求方式', trigger: 'change' }],
    quickCreate: {
      preset: 'dictData',
      dictType: 'sys_req_method',
      linkLabel: '新增方法',
    },
    props: {
      options: reqMethodOptions.value,
      placeholder: '请选择请求方式',
    },
  },
  {
    field: 'urlPath',
    label: '请求路径',
    type: 'input',
    span: 24,
    rules: [{ required: true, message: '请输入请求路径', trigger: 'blur' }],
    props: {
      placeholder: '请输入请求路径，支持Ant风格，如 /api/user/**',
    },
  },
  {
    field: 'apiVersion',
    label: '版本号',
    type: 'input',
    span: 8,
    props: {
      placeholder: '请输入版本号，如：v1.0',
    },
  },
  {
    field: 'moduleCode',
    label: '业务模块',
    type: 'input',
    span: 8,
    props: {
      placeholder: '请输入业务模块，如：sys, order, pay',
    },
  },
  {
    field: 'serviceId',
    label: '微服务ID',
    type: 'input',
    span: 24,
    props: {
      placeholder: '请输入微服务ID（微服务架构时使用）',
    },
  },
  {
    type: 'divider',
    label: '安全配置',
    props: {
      titlePlacement: 'left',
    },
    span: 24,
  },
  {
    field: 'authFlag',
    label: '需认证/鉴权',
    type: 'select',
    span: 8,
    defaultValue: '1',
    props: {
      options: yesNoOptions.value,
      clearable: false,
    },
  },
  {
    field: 'encryptFlag',
    label: '需报文加解密',
    type: 'select',
    span: 8,
    defaultValue: '0',
    props: {
      options: yesNoOptions.value,
      clearable: false,
    },
  },
  {
    field: 'tenantFlag',
    label: '启用租户隔离',
    type: 'select',
    span: 8,
    defaultValue: '0',
    props: {
      options: yesNoOptions.value,
      clearable: false,
    },
  },
  {
    field: 'limitFlag',
    label: '开启限流',
    type: 'select',
    span: 8,
    defaultValue: '0',
    props: {
      options: yesNoOptions.value,
      clearable: false,
    },
  },
  {
    field: 'sensitiveFields',
    label: '脱敏字段',
    type: 'textarea',
    span: 24,
    props: {
      placeholder: '请输入需脱敏字段，JSON数组格式，如 ["phone", "id_card"]',
      rows: 2,
    },
  },
  {
    type: 'divider',
    label: '其他信息',
    props: {
      titlePlacement: 'left',
    },
    span: 24,
  },
  {
    field: 'status',
    label: '状态',
    type: 'select',
    span: 8,
    defaultValue: '1',
    props: {
      options: statusOptions.value,
      clearable: false,
    },
  },
  {
    field: 'remark',
    label: '备注说明',
    type: 'textarea',
    span: 24,
    props: {
      placeholder: '请输入备注说明',
      rows: 3,
    },
  },
])

// 查看详情
async function handleView(row) {
  try {
    const res = await request.get('/system/apiConfig/getById', {
      params: { id: row.id },
    })
    if (res.code === 200) {
      currentConfig.value = res.data
      detailVisible.value = true
    }
  }
  catch {
    window.$message.error(t('system.apiConfig.detailFail'))
  }
}

// 编辑
function handleEdit(row) {
  crudRef.value?.showEdit(row)
}

// 删除
function handleDelete(row) {
  window.$dialog.warning({
    title: t('system.apiConfig.deleteTitle'),
    content: t('system.apiConfig.deleteContent'),
    positiveText: t('common.confirm'),
    negativeText: t('common.cancel'),
    onPositiveClick: async () => {
      try {
        const res = await request.post('/system/apiConfig/remove', null, {
          params: { id: row.id },
        })
        if (res.code === 200) {
          window.$message.success(t('system.apiConfig.deleteSuccess'))
          crudRef.value?.refresh()
        }
      }
      catch {
        window.$message.error(t('system.apiConfig.deleteFail'))
      }
    },
  })
}

// 自动注册接口配置
async function handleRegisterApiConfigs() {
  window.$dialog.warning({
    title: t('system.apiConfig.registerTitle'),
    content: t('system.apiConfig.registerContent'),
    positiveText: t('common.confirm'),
    negativeText: t('common.cancel'),
    onPositiveClick: async () => {
      try {
        registerLoading.value = true
        const res = await request.post('/apiConfig/registerApiConfigs')
        if (res.code === 200) {
          window.$message.success(t('system.apiConfig.registerSuccess'))
          crudRef.value?.refresh()
        }
      }
      catch {
        window.$message.error(t('system.apiConfig.registerFail'))
      }
      finally {
        registerLoading.value = false
      }
    },
  })
}

// 刷新缓存
async function handleRefreshCache() {
  window.$dialog.warning({
    title: t('system.apiConfig.refreshTitle'),
    content: t('system.apiConfig.refreshContent'),
    positiveText: t('common.confirm'),
    negativeText: t('common.cancel'),
    onPositiveClick: async () => {
      try {
        refreshLoading.value = true
        const res = await request.post('/apiConfig/refresh')
        if (res.code === 200) {
          window.$message.success(t('system.apiConfig.refreshSuccess'))
        }
      }
      catch {
        window.$message.error(t('system.apiConfig.refreshFail'))
      }
      finally {
        refreshLoading.value = false
      }
    },
  })
}

// 详情数据渲染前钩子 - 处理数据类型问题
function handleBeforeRenderDetail(data) {
  if (!data)
    return data

  // 将字符串类型的数字字段转换为数字类型，确保select组件能正确匹配
  const numberFields = ['status', 'authFlag', 'encryptFlag', 'tenantFlag', 'limitFlag']
  numberFields.forEach((field) => {
    if (data[field] !== null && data[field] !== undefined) {
      data[field] = Number(data[field])
    }
  })

  return data
}

// 表单提交前钩子 - 处理数据
function handleBeforeSubmit(formData) {
  // 确保数字字段是数字类型
  const numberFields = ['status', 'authFlag', 'encryptFlag', 'tenantFlag', 'limitFlag']
  numberFields.forEach((field) => {
    if (formData[field] !== null && formData[field] !== undefined) {
      formData[field] = Number(formData[field])
    }
  })

  return formData
}
</script>

<style scoped>
.api-config-page {
  height: 100%;
}

.detail-content {
  padding: 8px 0;
}
</style>
