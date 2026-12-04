import { api } from './request'

export const ROW_SCOPES = [
  { value: 'ALL', label: '全部数据' },
  { value: 'SELF', label: '仅本人创建' }
] as const

export interface DataPermRow {
  id: number
  entityId: number
  roleId: number
  roleCode?: string
  roleName?: string
  /** 逗号分隔字段编码，null/空 表示全部字段 */
  readFields?: string | null
  writeFields?: string | null
  rowScope: 'ALL' | 'SELF'
  status: number
  createdAt?: string
  updatedAt?: string
}

export interface DataPermForm {
  entityId: number
  roleId: number
  readFields: string[]
  writeFields: string[]
  rowScope: string
  status: number
}

/** 当前用户对某实体的有效权限（运行时）；null 字段表示全部 */
export interface EffectivePerm {
  readFields: string[] | null
  writeFields: string[] | null
  rowScope: 'ALL' | 'SELF'
}

export function fetchDataPerms(entityId: number): Promise<DataPermRow[]> {
  return api.get<DataPermRow[]>('/model/data-perm', { params: { entityId } })
}

export function createDataPerm(payload: DataPermForm): Promise<number> {
  return api.post<number>('/model/data-perm', payload)
}

export function updateDataPerm(id: number, payload: DataPermForm): Promise<void> {
  return api.put<void>(`/model/data-perm/${id}`, payload)
}

export function deleteDataPerm(id: number): Promise<void> {
  return api.delete<void>(`/model/data-perm/${id}`)
}

export function fetchEffectivePerm(entityId: number): Promise<EffectivePerm> {
  return api.get<EffectivePerm>(`/runtime/data/${entityId}/perm`)
}

/** 把后端返回的逗号串拆成数组（null/空 → 空数组） */
export function splitFields(raw?: string | null): string[] {
  if (!raw) return []
  return raw
    .split(',')
    .map(s => s.trim())
    .filter(Boolean)
}