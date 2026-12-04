import { api } from './request'

/** 字段结构指纹提交体（后端按 dataType/length/scale/required/uniqueFlag/defaultValue 比对）。 */
export interface FieldShape {
  dataType: string
  length?: number
  scale?: number
  required?: number
  uniqueFlag?: number
  defaultValue?: string
}

export interface FieldReviewRow {
  id: number
  entityId: number
  entityCode: string
  fieldCode: string
  changeType: 'MODIFY' | 'DROP'
  beforeJson: string
  afterJson?: string
  remark?: string
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'APPLIED'
  applicantId?: number
  applicantName?: string
  reviewerId?: number
  reviewerName?: string
  reviewedAt?: string
  createdAt?: string
}

export interface SubmitReviewPayload {
  entityId: number
  fieldCode: string
  changeType: 'MODIFY' | 'DROP'
  after?: FieldShape
  remark?: string
}

export const REVIEW_STATUS_TEXT: Record<string, string> = {
  PENDING: '待审批',
  APPROVED: '已批准（待保存生效）',
  REJECTED: '已驳回',
  APPLIED: '已生效'
}

export const REVIEW_STATUS_TYPE: Record<string, string> = {
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'info',
  APPLIED: 'primary'
}

export function fetchFieldReviews(entityId: number, status?: string) {
  return api.get<FieldReviewRow[]>('/model/field-review', {
    params: status ? { entityId, status } : { entityId }
  })
}

export function submitFieldReview(payload: SubmitReviewPayload) {
  return api.post<number>('/model/field-review', payload)
}

export function approveFieldReview(id: number, remark?: string) {
  return api.put<void>(`/model/field-review/${id}/approve`, null, { params: { remark } })
}

export function rejectFieldReview(id: number, remark?: string) {
  return api.put<void>(`/model/field-review/${id}/reject`, null, { params: { remark } })
}