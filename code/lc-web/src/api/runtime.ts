import { api } from './request'

export interface DataPage {
  total: number
  pageNum: number
  pageSize: number
  rows: Record<string, unknown>[]
}

export interface PageQuery {
  page?: number
  size?: number
  keyword?: string
  sortField?: string
  sortOrder?: 'asc' | 'desc'
}

export function fetchDataList(entityId: number, query: PageQuery = {}): Promise<DataPage> {
  return api.get<DataPage>(`/runtime/data/${entityId}`, {
    params: {
      page: query.page ?? 1,
      size: query.size ?? 20,
      ...(query.keyword ? { keyword: query.keyword } : {}),
      ...(query.sortField ? { sortField: query.sortField, sortOrder: query.sortOrder ?? 'asc' } : {})
    }
  })
}

export function fetchDataDetail(entityId: number, id: number | string): Promise<Record<string, unknown>> {
  return api.get<Record<string, unknown>>(`/runtime/data/${entityId}/${id}`)
}

export function createData(entityId: number, payload: Record<string, unknown>): Promise<number> {
  return api.post<number>(`/runtime/data/${entityId}`, payload)
}

export function updateData(entityId: number, id: number | string, payload: Record<string, unknown>): Promise<void> {
  return api.put<void>(`/runtime/data/${entityId}/${id}`, payload)
}

export function deleteData(entityId: number, id: number | string): Promise<void> {
  return api.delete<void>(`/runtime/data/${entityId}/${id}`)
}