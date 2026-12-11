<template>
  <div class="dict-type-page">
    <AiCrudPage
      ref="crudRef"
      api="/system/dict/type"
      :api-config="{
        list: 'get@/system/dict/type/page',
        detail: 'post@/system/dict/type/getById',
        add: 'post@/system/dict/type/add',
        update: 'post@/system/dict/type/edit',
        delete: 'post@/system/dict/type/removeBatch',
      }"
      :load-detail-on-edit="true"
      :search-schema="searchSchema"
      :columns="tableColumns"
      :edit-schema="editSchema"
      row-key="dictId"
      :edit-grid-cols="24"
      edit-label-placement="top"
      edit-label-align="left"
      :edit-x-gap="16"
      :edit-y-gap="8"
      edit-form-class="system-edit-form"
      edit-size="small"
      modal-width="960px"
      add-button-text="新增字典类型"
    />

    <n-drawer
      v-model:show="dataDrawerVisible"
      :width="dataDrawerWidth"
      placement="right"
      :trap-focus="false"
      to="body"
    >
      <n-drawer-content
        class="dict-data-drawer"
        :title="dataDrawerTitle"
        closable
        :native-scrollbar="false"
      >
        <DictDataPanel
          v-if="dataDrawerVisible && activeDictType"
          :dict-type="activeDictType"
          :dict-name="activeDictName"
          :show-back="false"
        />
      </n-drawer-content>
    </n-drawer>
  </div>
</template>

<script setup>
import { NTag } from 'naive-ui'
import { computed, h, ref } from 'vue'
import { AiCrudPage } from '@/components/ai-form'
import SystemTableCell from '@/components/common/SystemTableCell.vue'
import { request } from '@/utils'
import { createAutoCodeSync } from '@/utils/code-from-label'
import DictDataPanel from './components/DictDataPanel.vue'
import { buildSystemEditCards } from './schemas/systemEditLayout'

defineOptions({ name: 'DictType' })

const crudRef = ref(null)
const dataDrawerVisible = ref(false)
const activeDictType = ref('')
const activeDictName = ref('')
const dataDrawerWidth = 'min(1200px, 92vw)'
const dataDrawerTitle = computed(() => {
  const name = String(activeDictName.value || '').trim()
  return name ? `字典数据 · ${name}` : '字典数据'
})

const dictTypeAutoCode = createAutoCodeSync({
  scene: 'dictType',
  targetField: 'dictType',
})

// 字典状态选项
const statusOptions = [
  { label: '正常', value: 1 },
  { label: '禁用', value: 0 },
]

// 搜索表单配置
const searchSchema = [
  {
    field: 'dictName',
    label: '字典名称',
    type: 'input',
    props: {
      placeholder: '请输入字典名称',
    },
  },
  {
    field: 'dictType',
    label: '字典类型',
    type: 'input',
    props: {
      placeholder: '请输入字典类型',
    },
  },
  {
    field: 'dictStatus',
    label: '状态',
    type: 'select',
    props: {
      placeholder: '请选择状态',
      options: statusOptions,
    },
  },
]

// 管理字典数据：抽屉打开，避免跳页来回
function handleManageData(row) {
  activeDictType.value = String(row?.dictType || '')
  activeDictName.value = String(row?.dictName || '')
  dataDrawerVisible.value = true
}

// 编辑
function handleEdit(row) {
  crudRef.value?.showEdit(row)
}

// 删除
function handleDelete(row) {
  window.$dialog.warning({
    title: '确认删除',
    content: '确定要删除该字典类型吗？删除后将无法恢复！',
    positiveText: '确定',
    negativeText: '取消',
    onPositiveClick: async () => {
      try {
        const res = await request.post('/system/dict/type/remove', null, {
          params: { dictId: row.dictId },
        })
        if (res.code === 200) {
          window.$message.success('删除成功')
          crudRef.value?.refresh()
        }
      }
      catch {
        window.$message.error('删除失败')
      }
    },
  })
}

// 表格列配置
const tableColumns = computed(() => [
  {
    prop: 'dictName',
    label: '字典',
    minWidth: 240,
    render: row => h(SystemTableCell, {
      title: row.dictName,
      subtitle: row.dictType,
      interactive: true,
      tooltip: `管理字典数据：${row.dictName || row.dictType || '-'}`,
      onActivate: () => handleManageData(row),
    }),
  },
  {
    prop: 'dictStatus',
    label: '状态',
    width: 100,
    render: (row) => {
      return h(NTag, { type: row.dictStatus === 1 ? 'success' : 'error', size: 'small' }, { default: () => row.dictStatus === 1 ? '正常' : '禁用' },
      )
    },
  },
  {
    prop: 'remark',
    label: '备注',
    minWidth: 200,
  },
  {
    prop: 'createTime',
    label: '创建时间',
    width: 172,
  },
  {
    prop: 'action',
    label: '操作',
    width: 160,
    fixed: 'right',
    actions: [
      { label: '字典数据', key: 'dictData', onClick: handleManageData },
      { label: '编辑', key: 'edit', onClick: handleEdit },
      {
        label: '删除',
        key: 'delete',
        type: 'error',
        onClick: handleDelete,
        // 系统前缀字典与后端 SysDictTypeAccessPolicy 一致，前端隐藏删除
        visible: row => !String(row.dictType || '').toLowerCase().startsWith('sys_'),
      },
    ],
  },
])

// 编辑表单配置（与用户管理同款：卡片 + 24 栅格 span8）
const editSchema = buildSystemEditCards([
  {
    label: '基础信息',
    icon: 'forge:module',
    fields: [
      {
        field: 'dictName',
        label: '字典名称',
        type: 'input',
        rules: [{ required: true, message: '请输入字典名称', trigger: 'blur' }],
        props: { placeholder: '请输入字典名称' },
        onChange: dictTypeAutoCode.onSourceChange,
      },
      {
        field: 'dictType',
        label: '字典类型',
        type: 'input',
        rules: [{ required: true, message: '请输入字典类型', trigger: 'blur' }],
        disabled: ({ formData, context }) => Boolean(context?.isEdit || formData?.dictId),
        labelTip: '根据字典名称自动生成，可手动修改；保存后不可改',
        props: { placeholder: '自动生成，如：sys_user_sex' },
        onChange: dictTypeAutoCode.onTargetChange,
      },
      {
        field: 'dictStatus',
        label: '状态',
        type: 'radio',
        defaultValue: 1,
        rules: [{ required: true, type: 'number', message: '请选择状态', trigger: 'change' }],
        props: { options: statusOptions },
      },
      {
        field: 'remark',
        label: '备注',
        type: 'textarea',
        props: { placeholder: '请输入备注', rows: 3 },
      },
    ],
  },
])
</script>

<style scoped>
.dict-type-page {
  height: 100%;
}
</style>

<style>
.dict-data-drawer.n-drawer-content,
.dict-data-drawer .n-drawer-body-content-wrapper {
  height: 100%;
}

.dict-data-drawer .n-drawer-body-content-wrapper {
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 12px 16px 16px;
}

.dict-data-drawer .dict-data-page {
  flex: 1;
  min-height: 0;
}
</style>
