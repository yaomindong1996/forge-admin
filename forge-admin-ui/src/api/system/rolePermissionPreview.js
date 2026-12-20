import { request } from '@/utils'

export function listRolePreviewSubjects(roleId, keyword) {
  return request.get(`/system/role/${roleId}/permission-preview/subjects`, {
    params: { keyword },
    needTip: false,
  })
}

export function getRolePermissionPreview(roleId, params) {
  return request.get(`/system/role/${roleId}/permission-preview`, { params, needTip: false })
}
