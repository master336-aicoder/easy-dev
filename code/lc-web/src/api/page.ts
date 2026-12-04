import { api } from './request'

export type PageType = 'LIST' | 'FORM'

export interface PageRow {
  id: number
  appId: number
  entityId: number
  code: string
  name: string
  type: PageType
  viewId: number | null
  formId: number | null
  status: number
  version: number
  createdAt?: string
  updatedAt?: string
}

export interface PageDetail {
  page: PageRow
  configJson: string | null
}

export interface PageConfig {
  pageVersion?: string
  title?: string
  showSearch?: boolean
  searchPlaceholder?: string
  showCreate?: boolean
  showEdit?: boolean
  showDelete?: boolean
  pageSize?: number
  rowActions?: string[]
  width?: number
  labelWidth?: number
  showFooter?: boolean
  submitText?: string
  menu?: PageMenuConfig
}

/** 页面挂菜单配置：enabled 为 true 时保存页面会同步写入一条 PAGE 菜单。 */
export interface PageMenuConfig {
  enabled?: boolean
  parentId?: number
  sort?: number
  icon?: string
}

export interface PagePayload {
  code: string
  name: string
  type: PageType
  viewId?: number | null
  formId?: number | null
  configJson?: string
  remark?: string
}

export function fetchPages(params: {
  appId?: number
  entityId?: number
  type?: PageType
  keyword?: string
} = {}): Promise<PageRow[]> {
  return api.get<PageRow[]>('/model/page', { params })
}

export function fetchPage(id: number): Promise<PageDetail> {
  return api.get<PageDetail>(`/model/page/${id}`)
}

/** 运行时按编码取页面定义（停用/删除的页面会报 30002）。 */
export function fetchPageByCode(code: string): Promise<PageDetail> {
  return api.get<PageDetail>('/model/page/by-code', { params: { code } })
}

export function fetchPageConfig(id: number): Promise<string> {
  return api.get<string>(`/model/page/${id}/config`)
}

export function fetchDefaultPageConfig(type: PageType, title = '', withForm = false): Promise<string> {
  return api.get<string>('/model/page/default-config', { params: { type, title, withForm } })
}

export function createPage(entityId: number, payload: PagePayload): Promise<number> {
  return api.post<number>(`/model/page?entityId=${entityId}`, payload)
}

export function updatePage(id: number, payload: PagePayload): Promise<void> {
  return api.put<void>(`/model/page/${id}`, payload)
}

export function updatePageStatus(id: number, status: number): Promise<void> {
  return api.put<void>(`/model/page/${id}/status?status=${status}`)
}

export function deletePage(id: number): Promise<void> {
  return api.delete<void>(`/model/page/${id}`)
}