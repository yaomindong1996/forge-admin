import { request } from '@/utils/request'

export function listFieldPermissionObjects() {
  return request.get('/system/fieldPermission/objects')
}

/** 已配置业务对象摘要（列表优先） */
export function listFieldPermissionSummaries() {
  return request.get('/system/fieldPermission/summaries')
}

export function getFieldPermissionDetail(objectCode) {
  return request.get(`/system/fieldPermission/${encodeURIComponent(objectCode)}`)
}

export function listFieldPermissionTargets(options = {}) {
  return request.get('/system/fieldPermission/targets', options)
}

export function listFieldPermissionRoles(options = {}) {
  return request.get('/system/fieldPermission/roles', options)
}

export function saveRoleFieldAccess(data) {
  return request.post('/system/fieldPermission', data, { params: { scope: 'role' } })
}

export function listFieldPermissionPolicies(objectCode) {
  return request.get('/system/fieldPermission/list', { params: { objectCode } })
}

export function getEffectiveFieldPermission(objectCode) {
  return request.get('/system/fieldPermission/effective', { params: { objectCode } })
}

export function saveFieldPermission(data) {
  return request.post('/system/fieldPermission', data)
}

export function deleteFieldPermission(objectCode) {
  return request.post('/system/fieldPermission/remove', null, {
    params: { objectCode },
  })
}

export function refreshFieldPermissionCache() {
  return request.post('/system/fieldPermission/refreshCache')
}
