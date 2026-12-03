import { api } from './request'

/** 登录日志行。 */
export interface LoginLogRow {
  id: number
  username: string
  success: number
  message: string | null
  ip: string | null
  userAgent: string | null
  createdAt: string
}

export interface LoginLogPage {
  total: number
  pageNum: number
  pageSize: number
  rows: LoginLogRow[]
}

export interface LoginLogQuery {
  pageNum: number
  pageSize: number
  keyword?: string
  success?: number
}

/** 登录日志分页查询（仅管理员）。 */
export function fetchLoginLogs(params: LoginLogQuery) {
  return api.get<LoginLogPage>('/base/log/login/page', { params })
}
