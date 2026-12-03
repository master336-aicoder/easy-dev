import { api } from './request'

export interface AppRow {
  id: number
  code: string
  name: string
  icon: string | null
  remark: string | null
  sort: number
  status: number
  moduleCount: number
  entityCount: number
  createdAt: string
}

export interface AppPayload {
  code: string
  name: string
  icon?: string | null
  remark?: string | null
  sort?: number
}

export function fetchApps(keyword?: string): Promise<AppRow[]> {
  return api.get<AppRow[]>('/model/app', { params: keyword ? { keyword } : {} })
}

export function createApp(payload: AppPayload): Promise<number> {
  return api.post<number>('/model/app', payload)
}

export function updateApp(id: number, payload: AppPayload): Promise<void> {
  return api.put<void>(`/model/app/${id}`, payload)
}

export function updateAppStatus(id: number, status: number): Promise<void> {
  return api.put<void>(`/model/app/${id}/status`, undefined, { params: { status } })
}

export function deleteApp(id: number): Promise<void> {
  return api.delete<void>(`/model/app/${id}`)
}
