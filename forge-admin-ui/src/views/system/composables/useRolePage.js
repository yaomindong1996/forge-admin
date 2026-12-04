import { computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { request } from '@/utils'
import { applyRolePagePart1 } from './useRolePage.part1.js'

export function useRolePage() {
  const route = useRoute()
  const router = useRouter()
  const scopeFocus = computed(() => typeof route.query.permissionModule === 'string' && route.query.permissionModule
    ? { tab: 'scope', key: route.query.permissionModule }
    : null)
  const scopeFocusLabel = computed(() => typeof route.query.permissionPageName === 'string' ? route.query.permissionPageName : '所选业务页面')
  const page = applyRolePagePart1(scopeFocus)

  function clearScopeFocus() {
    const { permissionModule, permissionPageName, ...query } = route.query
    router.replace({ query })
  }

  watch([() => route.query.authorizeRole, () => route.query.permissionObject], async ([roleId, objectCode]) => {
    if (page.authModalVisible.value || typeof roleId !== 'string' || !/^\d+$/.test(roleId) || typeof objectCode !== 'string' || !objectCode)
      return
    try {
      const role = page.roleList.value.find(item => String(item.id) === roleId)
        ?? (await request.post('/system/role/getById', null, { params: { id: roleId }, needTip: false })).data
      if (route.query.authorizeRole !== roleId || route.query.permissionObject !== objectCode)
        return
      if (String(role?.id) !== roleId)
        throw new Error('当前角色不可用')
      await page.handleAuth(role, { tab: 'fields', key: objectCode })
      const { authorizeRole, permissionObject, ...query } = route.query
      await router.replace({ query })
    }
    catch (error) {
      window.$message.error(error?.message || '角色授权定位失败')
    }
  }, { immediate: true })

  onMounted(page.loadRoleList)
  return { ...page, scopeFocus, scopeFocusLabel, clearScopeFocus }
}
