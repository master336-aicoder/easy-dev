import { api } from './request'

export interface ViewRow {
  id: number
  appId: number
  entityId: number
  code: string
  name: string
  type: string
  isDefault: number
  status: number
  version: number
  createdAt: string
  updatedAt: string | null
}

export interface ViewDetail {
  view: ViewRow
  configJson: string | null
}

export interface ViewColumn {
  field: string
  label: string
  visible: boolean
  width: number
  sortable?: boolean
}

export interface ViewFilter {
  field: string
  op: string
  value?: string
}

export interface ViewConfig {
  viewVersion?: string
  columns: ViewColumn[]
  sort?: { field: string; order: string }
  pageSize?: number
  filters?: ViewFilter[]
  /** 或条件组：组间 OR、组内 AND，与 filters 之间仍为 AND。 */
  orGroups?: ViewFilter[][]
}

export function fetchViews(entityId: number, keyword?: string): Promise<ViewRow[]> {
  return api.get<ViewRow[]>('/model/view', {
    params: keyword ? { entityId, keyword } : { entityId }
  })
}

export function fetchView(id: number): Promise<ViewDetail> {
  return api.get<ViewDetail>(`/model/view/${id}`)
}

export function fetchViewConfig(id: number): Promise<string> {
  return api.get<string>(`/model/view/${id}/config`)
}

export function fetchDefaultView(entityId: number): Promise<ViewDetail | null> {
  return api.get<ViewDetail | null>('/model/view/default', { params: { entityId } })
}

export function createView(entityId: number, payload: Record<string, unknown>): Promise<number> {
  return api.post<number>(`/model/view?entityId=${entityId}`, payload)
}

export function updateView(id: number, payload: Record<string, unknown>): Promise<void> {
  return api.put<void>(`/model/view/${id}`, payload)
}

export function setDefaultView(id: number): Promise<void> {
  return api.put<void>(`/model/view/${id}/default`)
}

export function updateViewStatus(id: number, status: number): Promise<void> {
  return api.put<void>(`/model/view/${id}/status?status=${status}`)
}

export function deleteView(id: number): Promise<void> {
  return api.delete<void>(`/model/view/${id}`)
}