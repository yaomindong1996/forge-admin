import { computed, ref } from 'vue'
import { request } from '@/utils'
import { buildDataScopeCapabilityMap, mergeModuleDataScopeCapabilities } from '../role-data-scope'

function responseData(result, message) {
  if (result?.code !== 200)
    throw new Error(result?.message || message)
  return result.data
}

function collectAssignableKeys(nodes, keys = new Set()) {
  for (const node of nodes) {
    if (Number(node.resourceType) !== 1)
      keys.add(String(node.id))
    collectAssignableKeys(node.children || [], keys)
  }
  return keys
}

function resourceSignature(keys) {
  return JSON.stringify(keys.map(String).sort())
}

function scopePayload(settings) {
  return {
    defaultDataScope: settings.defaultDataScope,
    moduleScopes: settings.modules.map(({ moduleCode, dataScope }) => ({ moduleCode, dataScope })),
    ...(settings.customOrgSelectionEdited ? { customOrgIds: [...settings.customOrgIds].sort() } : {}),
  }
}

function normalizeScopeSettings(data, role) {
  const storedScope = data?.defaultDataScope === undefined ? role?.dataScope : data.defaultDataScope
  const defaultDataScope = storedScope == null ? null : Number(storedScope)
  return {
    defaultDataScope,
    customOrgIds: (data?.customOrgIds || []).map(String),
    legacyCustomOrgs: Boolean(data?.legacyCustomOrgs),
    organizations: data?.organizations,
    modules: (data?.modules || []).map((module) => {
      const dataScope = module.dataScope == null ? null : Number(module.dataScope)
      return { ...module, dataScope, effectiveDataScope: dataScope ?? defaultDataScope }
    }),
  }
}

export function useRoleAuthorization(role) {
  const clients = ref([])
  const clientCode = ref('pc')
  const resourceTree = ref([])
  const checkedKeys = ref([])
  const scopes = ref(normalizeScopeSettings(null, null))
  const loading = ref(false)
  const loadError = ref('')
  const originalResources = ref('')
  const originalScopes = ref('')
  const hasResourceChanges = computed(() => originalResources.value !== '' && originalResources.value !== resourceSignature(checkedKeys.value))
  const hasScopeChanges = computed(() => originalScopes.value !== '' && originalScopes.value !== JSON.stringify(scopePayload(scopes.value)))
  let sequence = 0

  function applyScopes(data, capabilityMap) {
    const normalized = normalizeScopeSettings(data, role.value)
    normalized.modules = mergeModuleDataScopeCapabilities(normalized.modules, capabilityMap)
    scopes.value = normalized
    originalScopes.value = JSON.stringify(scopePayload(scopes.value))
  }

  async function loadAuthorization(nextClient) {
    const roleId = role.value?.id
    if (!roleId)
      return
    const current = ++sequence
    const opening = nextClient == null
    loading.value = true
    loadError.value = ''
    originalResources.value = ''
    resourceTree.value = []
    checkedKeys.value = []
    try {
      if (opening) {
        originalScopes.value = ''
        scopes.value = normalizeScopeSettings(null, role.value)
        const [clientResult, scopeResult, configResult] = await Promise.all([
          request.get('/system/client/list', { needTip: false }).catch(() => null),
          request.get(`/system/role/${roleId}/dataScopes`, { needTip: false }),
          request.get('/system/dataScopeConfig/list', { needTip: false }).catch(() => null),
        ])
        if (current !== sequence)
          return
        clients.value = clientResult?.code === 200 && clientResult.data?.length
          ? clientResult.data
          : [{ clientCode: 'pc', clientName: 'PC端' }]
        if (!clients.value.some(client => client.clientCode === clientCode.value))
          clientCode.value = clients.value[0].clientCode
        const capabilityMap = configResult?.code === 200
          ? buildDataScopeCapabilityMap(configResult.data || [])
          : new Map()
        applyScopes(responseData(scopeResult, '数据范围加载失败'), capabilityMap)
      }
      else {
        clientCode.value = nextClient
      }

      const [treeResult, resourcesResult] = await Promise.all([
        request.get('/system/resource/assignable-tree', { params: { clientCode: clientCode.value }, needTip: false }),
        request.get(`/system/role/${roleId}/resources`, { params: { clientCode: clientCode.value, includeParents: true }, needTip: false }),
      ])
      if (current !== sequence)
        return
      const tree = responseData(treeResult, '业务页面加载失败') || []
      const keys = responseData(resourcesResult, '功能权限加载失败') || []
      const assignable = collectAssignableKeys(tree)
      resourceTree.value = tree
      checkedKeys.value = keys.filter(id => assignable.has(String(id)))
      originalResources.value = resourceSignature(checkedKeys.value)
    }
    catch (error) {
      if (current === sequence)
        loadError.value = error?.message || '权限配置加载失败'
    }
    finally {
      if (current === sequence)
        loading.value = false
    }
  }

  async function saveScopes() {
    const result = await request.post(`/system/role/${role.value.id}/dataScopes`, scopePayload(scopes.value), { needTip: false })
    const configResult = await request.get('/system/dataScopeConfig/list', { needTip: false }).catch(() => null)
    const capabilityMap = configResult?.code === 200
      ? buildDataScopeCapabilityMap(configResult.data || [])
      : new Map()
    applyScopes(responseData(result, '数据范围保存失败'), capabilityMap)
  }

  async function saveResources() {
    const result = await request.post(`/system/role/${role.value.id}/resources`, checkedKeys.value, {
      params: { clientCode: clientCode.value },
      needTip: false,
    })
    responseData(result, '功能权限保存失败')
    originalResources.value = resourceSignature(checkedKeys.value)
  }

  const retryAuthorization = () => loadAuthorization(originalScopes.value ? clientCode.value : undefined)
  return { clients, clientCode, resourceTree, checkedKeys, scopes, loading, loadError, hasResourceChanges, hasScopeChanges, loadAuthorization, retryAuthorization, saveScopes, saveResources }
}
