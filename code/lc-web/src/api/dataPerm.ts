import { api } from './request'

/** 行级范围：ALL 全部；SELF 仅本人；DEPT 本部门；DEPT_SUB 本部门及下级。 */
export const ROW_SCOPES = [
  { value: 'ALL', label: '全部数据' },
  { value: 'SELF', label: '仅本人创建' },
  { value: 'DEPT', label: '本部门' },
  { value: 'DEPT_SUB', label: '本部门及下级' }
] as const

export type RowScope = 'ALL' | 'SELF' | 'DEPT' | 'DEPT_SUB'

export function scopeLabel(scope?: string | null): string {
  switch (scope) {
    case 'SELF':
      return '仅本人创建'
    case 'DEPT':
      return '本部门'
    case 'DEPT_SUB':
      return '本部门及下级'
    default:
      return '全部数据'
  }
}

export interface DataPermRow {
  id: number
  entityId: number
  roleId: number
  roleCode?: string
  roleName?: string
  /** 逗号分隔字段编码，null/空 表示全部字段 */
  readFields?: string | null
  writeFields?: string | null
  rowScope: RowScope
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
  rowScope: RowScope
  /** 行范围为 DEPT / DEPT_SUB 时命中的部门数量 */
  deptCount?: number
}

/** 权限变更审计行 */
export interface DataPermLogRow {
  id: number
  permId: number
  entityId: number
  roleId: number
  action: 'CREATE' | 'UPDATE' | 'DELETE'
  rowScope?: string | null
  readFields?: string | null
  writeFields?: string | null
  status?: number | null
  operatorId?: number
  operatorName?: string
  createdAt?: string
}

export function fetchDataPerms(entityId: number): Promise<DataPermRow[]> {
  return api.get<DataPermRow[]>('/model/data-perm', { params: { entityId } })
}

export function fetchPermLogs(entityId: number): Promise<DataPermLogRow[]> {
  return api.get<DataPermLogRow[]>('/model/data-perm/logs', { params: { entityId } })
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
