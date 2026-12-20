import { useDialog } from 'naive-ui'
import { computed, ref, watch } from 'vue'
import { listFieldPermissionTargets } from '@/api/system/fieldPermission'
import { useUserStore } from '@/store'

export function useRolePermissionFields(role) {
  const user = role.value?.id ? useUserStore() : null
  const dialog = user ? useDialog() : null
  const editor = ref(null)
  const targets = ref([])
  const loading = ref(false)
  const error = ref('')
  const loaded = ref(false)
  const changeCount = computed(() => editor.value?.changeCount ?? 0)
  const unavailable = computed(() => {
    if (!role.value?.id || !user)
      return ''
    if (role.value.tenantId != null && String(role.value.tenantId) !== String(user.tenantId))
      return '切换到角色所在租户后可配置字段权限'
    const permissions = user.getDataPermission || []
    return user.isAdmin || permissions.includes('**') || permissions.includes('system:fieldPermission:query')
      ? ''
      : '当前账号缺少字段权限查询权限'
  })

  async function loadTargets() {
    if (!role.value?.id || !user || unavailable.value || loading.value)
      return
    loading.value = true
    error.value = ''
    try {
      const result = await listFieldPermissionTargets({ needTip: false })
      if (result.code !== 200)
        throw new Error(result.message || '字段权限目录加载失败')
      targets.value = result.data || []
      loaded.value = true
    }
    catch (cause) {
      error.value = cause?.message || '字段权限目录加载失败'
    }
    finally {
      loading.value = false
    }
  }

  function leave(next) {
    if (!changeCount.value) {
      next()
      return
    }
    dialog.warning({
      title: '放弃未保存的字段权限？',
      content: '继续后会清除当前业务页面的字段权限草稿。',
      positiveText: '放弃并继续',
      negativeText: '继续编辑',
      onPositiveClick: next,
    })
  }

  watch([() => role.value?.id, unavailable], () => {
    if (!loaded.value)
      loadTargets()
  }, { immediate: true })

  return { editor, targets, loading, error, unavailable, changeCount, loadTargets, leave }
}
