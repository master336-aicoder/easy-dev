import http from './request'

export interface UserRow {
  id: number
  username: string
  displayName: string
  deptId: number | null
  deptName: string | null
  mobile: string | null
  email: string | null
  status: number
  roleCodes: string | null
  roleNames: string | null
  lastLoginAt: string | null
  createdAt: string | null
  /** 行内开关的加载态，仅前端使用 */
  _busy?: boolean
}

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  rows: T[]
}

export interface DeptNode {
  id: number
  name: string
  code: string
  parentId: number | null
  children: DeptNode[]
}

export interface RoleOption {
  id: number
  code: string
  name: string
  dataScope: number
}

export function fetchUsers(pageNum: number, pageSize: number, keyword = ''): Promise<PageResult<UserRow>> {
  return http.get('/base/user/page', { params: { pageNum, pageSize, keyword } })
}

export function fetchDeptTree(): Promise<DeptNode[]> {
  return http.get('/base/dept/tree')
}

export function fetchRoleOptions(): Promise<RoleOption[]> {
  return http.get('/base/role/options')
}

export function createUser(payload: Record<string, unknown>): Promise<number> {
  return http.post('/base/user', payload)
}

export function updateUser(id: number, payload: Record<string, unknown>): Promise<void> {
  return http.put(`/base/user/${id}`, payload)
}

export function changeUserStatus(id: number, enabled: boolean): Promise<void> {
  return http.put(`/base/user/${id}/status`, null, { params: { enabled } })
}

export function resetUserPassword(id: number, password: string): Promise<void> {
  return http.put(`/base/user/${id}/password`, { password })
}