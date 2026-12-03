import { api } from './request'

export interface DeptNode {
  id: number
  name: string
  code: string
  parentId: number | null
  leader: string | null
  sort: number
  children: DeptNode[]
}

export function fetchDeptTree(): Promise<DeptNode[]> {
  return api.get<DeptNode[]>('/base/dept/tree')
}

export function createDept(payload: Record<string, unknown>): Promise<number> {
  return api.post<number>('/base/dept', payload)
}

export function updateDept(id: number, payload: Record<string, unknown>): Promise<void> {
  return api.put<void>(`/base/dept/${id}`, payload)
}

export function deleteDept(id: number): Promise<void> {
  return api.delete<void>(`/base/dept/${id}`)
}

export function moveDept(id: number, parentId: number | null, sort: number): Promise<void> {
  return api.put<void>(`/base/dept/${id}/move`, { parentId, sort })
}
