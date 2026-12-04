import { api } from './request'

export interface EntityRow {
  id: number
  appId: number
  moduleId: number
  code: string
  name: string
  tableName: string
  pkStrategy: string
  remark: string | null
  status: number
  fieldCount: number
  createdAt: string
}

export interface FieldItem {
  id?: number
  code: string
  columnName?: string
  name: string
  dataType: string
  length?: number | null
  scale?: number | null
  required?: number
  uniqueFlag?: number
  defaultValue?: string | null
  dictCode?: string | null
  refEntityId?: number | null
  sort?: number
}

export interface EntityDetail {
  id: number
  appId: number
  moduleId: number
  code: string
  name: string
  tableName: string
  pkStrategy: string
  remark: string | null
  status: number
  fields: FieldItem[]
  /** 已发布（结构锁定）的字段编码，改结构或删除需先走变更评审 */
  lockedFields?: string[]
}

export interface EntityPayload {
  appId: number
  moduleId?: number | null
  code: string
  name: string
  pkStrategy?: string
  remark?: string | null
  fields?: FieldItem[]
}

export const FIELD_TYPES = [
  { value: 'STRING', label: '文本' },
  { value: 'TEXT', label: '长文本' },
  { value: 'INT', label: '整数' },
  { value: 'BIGINT', label: '长整数' },
  { value: 'DECIMAL', label: '小数' },
  { value: 'BOOL', label: '布尔' },
  { value: 'DATE', label: '日期' },
  { value: 'DATETIME', label: '日期时间' },
  { value: 'DICT', label: '字典' },
  { value: 'REF', label: '引用' }
]

export const PK_STRATEGIES = [
  { value: 'AUTO', label: '自增' },
  { value: 'SNOWFLAKE', label: '雪花' },
  { value: 'UUID', label: 'UUID' }
]

export function fetchEntities(appId: number, moduleId?: number, keyword?: string): Promise<EntityRow[]> {
  const params: Record<string, unknown> = { appId }
  if (moduleId) params.moduleId = moduleId
  if (keyword) params.keyword = keyword
  return api.get<EntityRow[]>('/model/entity', { params })
}

export function fetchEntity(id: number): Promise<EntityDetail> {
  return api.get<EntityDetail>(`/model/entity/${id}`)
}

/** 运行时渲染专用：登录即可读，只返回字段渲染所需信息（设计器接口仍限管理员）。 */
export interface RuntimeEntity {
  id: number
  code: string
  name: string
  tableName: string
  status: number
  fields: FieldItem[]
}

export function fetchRuntimeEntity(id: number): Promise<RuntimeEntity> {
  return api.get<RuntimeEntity>(`/runtime/meta/entity/${id}`)
}

export function createEntity(payload: EntityPayload): Promise<number> {
  return api.post<number>('/model/entity', payload)
}

export function updateEntity(id: number, payload: EntityPayload): Promise<void> {
  return api.put<void>(`/model/entity/${id}`, payload)
}

export function updateEntityStatus(id: number, status: number): Promise<void> {
  return api.put<void>(`/model/entity/${id}/status`, undefined, { params: { status } })
}

export function deleteEntity(id: number): Promise<void> {
  return api.delete<void>(`/model/entity/${id}`)
}

export interface DdlPreview {
  changeType: string
  ddl: string
}

export interface PublishResult {
  version: number
  changeType: string
  tableName: string
  statements: string[]
}

export interface ReleaseRow {
  id: number
  version: number
  tableName: string
  changeType: string
  ddlText: string | null
  createdAt: string
}

export function fetchDdl(id: number): Promise<DdlPreview> {
  return api.get<DdlPreview>(`/model/entity/${id}/ddl`)
}

export function publishEntity(id: number): Promise<PublishResult> {
  return api.post<PublishResult>(`/model/entity/${id}/publish`)
}

export function fetchReleases(id: number): Promise<ReleaseRow[]> {
  return api.get<ReleaseRow[]>(`/model/entity/${id}/releases`)
}

export interface ColumnChange {
  column: string
  currentDefinition: string | null
  targetDefinition: string | null
  action: string
  note: string
}

/** 元数据与物理表的结构差异。 */
export interface StructurePlan {
  entityId: number
  entityCode: string
  tableName: string
  tableExists: boolean
  upToDate: boolean
  addCount: number
  modifyCount: number
  extraCount: number
  changes: ColumnChange[]
  statements: string[]
}

export function fetchStructure(id: number): Promise<StructurePlan> {
  return api.get<StructurePlan>(`/model/entity/${id}/structure`)
}

/** 把已审批的元数据 ALTER 到物理表。 */
export function applyStructure(id: number): Promise<PublishResult> {
  return api.post<PublishResult>(`/model/entity/${id}/structure/apply`)
}