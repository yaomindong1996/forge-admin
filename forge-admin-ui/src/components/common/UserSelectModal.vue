<template>
  <n-modal
    v-model:show="visible"
    preset="card"
    :title="title"
    style="width: 800px; max-width: 90vw"
    :mask-closable="false"
    @after-leave="handleClose"
  >
    <div class="user-select-container">
      <!-- 搜索条件 -->
      <div class="search-bar">
        <n-space :wrap="true" :size="[8, 8]">
          <n-input
            v-model:value="searchForm.keyword"
            placeholder="用户名/姓名"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
          <n-tree-select
            v-model:value="searchForm.deptId"
            :options="scopedDeptTreeOptions"
            :placeholder="lockedOrgId ? '默认当前组织范围' : '选择部门'"
            clearable
            style="width: 200px"
          />
          <n-button type="primary" @click="handleSearch">
            <template #icon>
              <i class="i-material-symbols:search" />
            </template>
            搜索
          </n-button>
          <n-button @click="handleReset">
            <template #icon>
              <i class="i-material-symbols:refresh" />
            </template>
            重置
          </n-button>
        </n-space>
      </div>

      <!-- 用户列表 -->
      <n-data-table
        :columns="columns"
        :data="userList"
        :loading="loading"
        :row-key="row => String(row.id)"
        :checked-row-keys="checkedKeys"
        :scroll-x="560"
        :single-line="false"
        :max-height="400"
        @update:checked-row-keys="handleCheck"
      >
        <!-- loading 期间不要闪「无数据」：部门树慢时原先会先等树再请求用户 -->
        <template #empty>
          <span v-if="!loading">无数据</span>
        </template>
      </n-data-table>

      <div v-if="multiple && checkedKeys.length" class="selected-summary">
        已选 {{ checkedKeys.length }} 人：{{ selectedSummary }}
      </div>

      <!-- 分页 -->
      <div class="pagination-wrapper">
        <n-pagination
          v-model:page="pagination.page"
          v-model:page-size="pagination.pageSize"
          :item-count="pagination.total"
          :page-sizes="[10, 20, 50, 100]"
          show-size-picker
          @update:page="loadUserList"
          @update:page-size="loadUserList"
        />
      </div>
    </div>

    <template #footer>
      <n-space justify="end">
        <n-button @click="handleClose">
          取消
        </n-button>
        <n-button type="primary" :disabled="!allowEmpty && checkedKeys.length === 0" @click="handleConfirm">
          确定
        </n-button>
      </n-space>
    </template>
  </n-modal>
</template>

<script setup>
import { NTag } from 'naive-ui'
import { computed, h, reactive, ref, watch } from 'vue'
import { request } from '@/utils/http'

const props = defineProps({
  show: {
    type: Boolean,
    default: false,
  },
  title: {
    type: String,
    default: '选择用户',
  },
  multiple: {
    type: Boolean,
    default: false,
  },
  selectedUsers: {
    type: Array,
    default: () => [],
  },
  userStatus: {
    type: [String, Number],
    default: null,
  },
  allowEmpty: {
    type: Boolean,
    default: false,
  },
  // 级联锁定组织：传入后人员选择范围限定在该组织内（可进一步选子组织）
  orgId: {
    type: [String, Number],
    default: null,
  },
  // 是否包含子组织人员：false 时仅查询直属该组织的用户
  includeChildren: {
    type: Boolean,
    default: true,
  },
})

const emit = defineEmits(['update:show', 'confirm'])

// 状态
const visible = ref(false)
const loading = ref(false)
const userList = ref([])
const checkedKeys = ref([])
// 多选时换关键词/翻页后旧行不在当前列表里，确认时仍需拿到已勾选人员的完整信息
const knownUsers = ref(new Map())
const selectedSummary = computed(() => checkedKeys.value
  .map(key => knownUsers.value.get(String(key)))
  .map(user => user?.realName || user?.name || user?.username)
  .filter(Boolean)
  .join('、'))
const deptTreeOptions = ref([])
const deptNameMap = ref(new Map())

const lockedOrgId = computed(() => {
  return props.orgId === null || props.orgId === undefined || props.orgId === '' ? null : props.orgId
})

// 锁定组织时部门树只展示该组织子树，用户可在范围内进一步缩小到子组织
const scopedDeptTreeOptions = computed(() => {
  if (!lockedOrgId.value)
    return deptTreeOptions.value
  const subtree = findDeptSubtree(deptTreeOptions.value, lockedOrgId.value)
  return subtree ? [subtree] : []
})

function findDeptSubtree(nodes = [], orgId) {
  for (const node of nodes) {
    if (String(node.value) === String(orgId))
      return node
    const matched = Array.isArray(node.children) && node.children.length
      ? findDeptSubtree(node.children, orgId)
      : null
    if (matched)
      return matched
  }
  return null
}

// 搜索条件
const searchForm = reactive({
  keyword: '',
  deptId: null,
})

// 分页
const pagination = reactive({
  page: 1,
  pageSize: 10,
  total: 0,
})

// 表格列 - 使用 computed 确保响应式
const columns = computed(() => [
  {
    type: 'selection',
    multiple: props.multiple,
  },
  {
    title: '用户名',
    key: 'username',
    width: 120,
  },
  {
    title: '姓名',
    key: 'realName',
    width: 120,
    render: row => row.realName || row.name || row.nickname || '-',
  },
  {
    title: '部门',
    key: 'deptName',
    ellipsis: {
      tooltip: true,
    },
  },
  {
    title: '状态',
    key: 'status',
    width: 80,
    render: (row) => {
      return h(NTag, {
        type: row.userStatus === 1 ? 'success' : 'default',
        size: 'small',
      }, {
        default: () => row.userStatus === 1 ? '正常' : '禁用',
      })
    },
  },
])

// 监听显示状态
watch(() => props.show, async (val) => {
  visible.value = val
  if (val) {
    // 级联锁定组织时默认选中该组织，保证打开即按组织范围加载人员
    searchForm.deptId = lockedOrgId.value
    rememberUsers(props.selectedUsers)
    checkedKeys.value = props.selectedUsers.map(u => String(u.id))
    // 部门树仅用于展示部门名/筛选；与用户列表并行请求，避免演示环境树接口慢时表格长时间空白
    loading.value = true
    try {
      await Promise.all([loadDeptTree(), loadUserList({ manageLoading: false })])
      userList.value = userList.value.map(normalizeUser)
    }
    finally {
      loading.value = false
    }
  }
})

watch(visible, (val) => {
  emit('update:show', val)
})

// 加载部门树
async function loadDeptTree() {
  try {
    const res = await request.get('/system/org/tree')
    if (res.code === 200 && res.data) {
      deptTreeOptions.value = formatDeptTree(res.data)
      deptNameMap.value = buildDeptNameMap(res.data)
    }
  }
  catch (e) {
    console.error('加载部门树失败', e)
  }
}

// 格式化部门树
function formatDeptTree(depts) {
  return depts.map(dept => ({
    label: dept.name || dept.orgName,
    key: dept.id,
    value: dept.id,
    children: dept.children ? formatDeptTree(dept.children) : undefined,
  }))
}

function buildDeptNameMap(depts, map = new Map()) {
  depts.forEach((dept) => {
    map.set(dept.id, dept.name || dept.orgName)
    if (dept.children?.length)
      buildDeptNameMap(dept.children, map)
  })
  return map
}

function normalizeUser(user) {
  const deptName = user.deptName || user.orgName || deptNameMap.value.get(user.createDept) || ''
  return {
    ...user,
    name: user.name || user.realName || user.nickname || user.username,
    realName: user.realName || user.name || user.nickname,
    deptName,
  }
}

function buildUserListQuery() {
  const effectiveOrgId = searchForm.deptId || lockedOrgId.value
  return {
    pageNum: pagination.page,
    pageSize: pagination.pageSize,
    keyword: searchForm.keyword || undefined,
    orgId: effectiveOrgId || undefined,
    directOrgOnly: effectiveOrgId && !props.includeChildren ? true : undefined,
    userStatus: props.userStatus ?? undefined,
  }
}

// 加载用户列表
async function loadUserList({ manageLoading = true } = {}) {
  if (manageLoading)
    loading.value = true
  try {
    const res = await request.get('/system/user/page', { params: buildUserListQuery() })
    if (res.code === 200 && res.data) {
      userList.value = (res.data.records || []).map(normalizeUser)
      rememberUsers(userList.value)
      pagination.total = res.data.total || 0
    }
  }
  catch (e) {
    console.error('加载用户列表失败', e)
  }
  finally {
    if (manageLoading)
      loading.value = false
  }
}

// 搜索
function handleSearch() {
  pagination.page = 1
  loadUserList()
}

// 重置
function handleReset() {
  searchForm.keyword = ''
  searchForm.deptId = lockedOrgId.value
  pagination.page = 1
  loadUserList()
}

// 选择处理
function handleCheck(keys) {
  if (props.multiple) {
    checkedKeys.value = keys.map(String)
  }
  else {
    // 单选模式
    checkedKeys.value = keys.length > 0 ? [String(keys[keys.length - 1])] : []
  }
}

function rememberUsers(users = []) {
  const next = new Map(knownUsers.value)
  users.forEach((user) => {
    if (user?.id !== null && user?.id !== undefined)
      next.set(String(user.id), user)
  })
  knownUsers.value = next
}

// 确认
function handleConfirm() {
  const selectedUsers = checkedKeys.value
    .map(key => knownUsers.value.get(String(key)))
    .filter(Boolean)
  emit('confirm', props.multiple ? selectedUsers : selectedUsers[0])
  handleClose()
}

// 关闭
function handleClose() {
  visible.value = false
  checkedKeys.value = []
  knownUsers.value = new Map()
  searchForm.keyword = ''
  searchForm.deptId = null
}
</script>

<style scoped>
.user-select-container {
  display: flex;
  flex-direction: column;
  gap: 16px;
  width: 100%;
  max-width: 100%;
  min-width: 0;
  overflow: hidden;
}

.search-bar {
  box-sizing: border-box;
  width: 100%;
  max-width: 100%;
  min-width: 0;
  padding: 12px;
  background: var(--bg-secondary);
  border-radius: 4px;
}

.selected-summary {
  color: var(--text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  padding-top: 12px;
}
</style>
