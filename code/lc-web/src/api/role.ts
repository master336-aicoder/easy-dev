import { api } from './request'

export interface RoleOption {
  id: number
  code: string
  name: string
  dataScope: number
}

export interface RoleRow {
  id: number
  code: string
  name: string
  dataScope: number
  remark: string | null
  memberCount: number
  menuCount: number
  createdAt: string | null
}

export interface MenuNode {
  id: number
  code: string
  name: string
  icon: string | null
  path: string | null
  type: string
  sort: number
  children: MenuNode[]
}

export function fetchRoleOptions(): Promise<RoleOption[]> {
  return api.get<RoleOption[]>('/base/role/options')
}

export function fetchRoles(): Promise<RoleRow[]> {
  return api.get<RoleRow[]>('/base/role')
}

export function createRole(payload: Record<string, unknown>): Promise<number> {
  return api.post<number>('/base/role', payload)
}

export function updateRole(id: number, payload: Record<string, unknown>): Promise<void> {
  return api.put<void>(`/base/role/${id}`, payload)
}

export function deleteRole(id: number): Promise<void> {
  return api.delete<void>(`/base/role/${id}`)
}

export function fetchRoleMenus(id: number): Promise<number[]> {
  return api.get<number[]>(`/base/role/${id}/menus`)
}

export function assignRoleMenus(id: number, menuIds: number[]): Promise<void> {
  return api.put<void>(`/base/role/${id}/menus`, menuIds)
}

export function fetchMenuTree(): Promise<MenuNode[]> {
  return api.get<MenuNode[]>('/base/menu/all')
}
