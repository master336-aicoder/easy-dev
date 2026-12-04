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
  /** 视图 id：服务端按该视图配置的 filters 下推筛选条件 */
  viewId?: number
}

export function fetchDataList(entityId: number, query: PageQuery = {}): Promise<DataPage> {
  return api.get<DataPage>(`/runtime/data/${entityId}`, {
    params: {
      page: query.page ?? 1,
      size: query.size ?? 20,
      ...(query.keyword ? { keyword: query.keyword } : {}),
      ...(query.sortField ? { sortField: query.sortField, sortOrder: query.sortOrder ?? 'asc' } : {}),
      ...(query.viewId ? { viewId: query.viewId } : {})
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

// ---- 子表（主从明细）：外键只从查询参数给，父行 id 走路径 ----

export function fetchSubRows(
  parentEntityId: number,
  parentId: number | string,
  childEntityId: number,
  foreignKey: string
): Promise<Record<string, unknown>[]> {
  return api.get<Record<string, unknown>[]>(
    `/runtime/data/${parentEntityId}/${parentId}/sub/${childEntityId}`,
    { params: { foreignKey } }
  )
}

export function createSubRow(
  parentEntityId: number,
  parentId: number | string,
  childEntityId: number,
  foreignKey: string,
  payload: Record<string, unknown>
): Promise<number> {
  return api.post<number>(
    `/runtime/data/${parentEntityId}/${parentId}/sub/${childEntityId}`,
    payload,
    { params: { foreignKey } }
  )
}

export function updateSubRow(
  parentEntityId: number,
  parentId: number | string,
  childEntityId: number,
  childId: number | string,
  foreignKey: string,
  payload: Record<string, unknown>
): Promise<void> {
  return api.put<void>(
    `/runtime/data/${parentEntityId}/${parentId}/sub/${childEntityId}/${childId}`,
    payload,
    { params: { foreignKey } }
  )
}

export function deleteSubRow(
  parentEntityId: number,
  parentId: number | string,
  childEntityId: number,
  childId: number | string,
  foreignKey: string
): Promise<void> {
  return api.delete<void>(
    `/runtime/data/${parentEntityId}/${parentId}/sub/${childEntityId}/${childId}`,
    { params: { foreignKey } }
  )
}