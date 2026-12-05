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
  roleIds?: number[]
}

/** 页面菜单的实际授权结果，供设计器回显。menuId 为空表示尚未挂菜单。 */
export interface MenuGrant {
  menuId: number | null
  parentId: number | null
  visible: number
  roleIds: number[]
}

/** 菜单授权变更 / 管理员越权放行审计行。 */
export interface MenuGrantLogRow {
  id: number
  menuId: number | null
  pageId: number | null
  pageCode: string | null
  pageName: string | null
  action: string
  beforeRoleIds: string | null
  afterRoleIds: string | null
  operatorId: number | null
  operatorName: string | null
  remark: string | null
  createdAt: string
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

/** 运行时按编码取页面定义（停用/删除的页面报 30002，无权限报 20002，由页面自己展示原因）。 */
export function fetchPageByCode(code: string): Promise<PageDetail> {
  return api.get<PageDetail>('/model/page/by-code', { params: { code }, silent: true })
}

export function fetchPageConfig(id: number): Promise<string> {
  return api.get<string>(`/model/page/${id}/config`)
}

export function fetchDefaultPageConfig(type: PageType, title = '', withForm = false): Promise<string> {
  return api.get<string>('/model/page/default-config', { params: { type, title, withForm } })
}

export function fetchMenuGrant(id: number): Promise<MenuGrant> {
  return api.get<MenuGrant>(`/model/page/${id}/menu-grant`)
}

export function fetchMenuGrantLogs(pageId: number): Promise<MenuGrantLogRow[]> {
  return api.get<MenuGrantLogRow[]>(`/model/page/${pageId}/menu-grant/logs`)
}

export function fetchAdminBypassLogs(): Promise<MenuGrantLogRow[]> {
  return api.get<MenuGrantLogRow[]>('/model/page/admin-bypass/logs')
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