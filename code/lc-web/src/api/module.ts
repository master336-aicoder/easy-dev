import { api } from './request'

export interface ModuleNode {
  id: number
  appId: number
  parentId: number
  code: string
  name: string
  icon: string | null
  sort: number
  status: number
  entityCount: number
  children: ModuleNode[]
}

export interface ModulePayload {
  appId: number
  parentId?: number
  code: string
  name: string
  icon?: string | null
  sort?: number
}

export function fetchModuleTree(appId: number): Promise<ModuleNode[]> {
  return api.get<ModuleNode[]>('/model/module', { params: { appId } })
}

export function createModule(payload: ModulePayload): Promise<number> {
  return api.post<number>('/model/module', payload)
}

export function updateModule(id: number, payload: ModulePayload): Promise<void> {
  return api.put<void>(`/model/module/${id}`, payload)
}

export function updateModuleStatus(id: number, status: number): Promise<void> {
  return api.put<void>(`/model/module/${id}/status`, undefined, { params: { status } })
}

export function deleteModule(id: number): Promise<void> {
  return api.delete<void>(`/model/module/${id}`)
}
