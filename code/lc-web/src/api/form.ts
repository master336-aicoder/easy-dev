import { api } from './request'

export interface FormRow {
  id: number
  appId: number
  entityId: number
  code: string
  name: string
  mode: string
  status: number
  version: number
  createdAt: string
  updatedAt: string | null
}

export interface FormDetail {
  form: FormRow
  schemaJson: string | null
}

export const FORM_MODES = [
  { value: 'CREATE', label: '新增' },
  { value: 'EDIT', label: '编辑' },
  { value: 'VIEW', label: '查看' }
]

export function fetchForms(entityId: number, keyword?: string): Promise<FormRow[]> {
  return api.get<FormRow[]>('/model/form', {
    params: keyword ? { entityId, keyword } : { entityId }
  })
}

export function fetchForm(id: number): Promise<FormDetail> {
  return api.get<FormDetail>(`/model/form/${id}`)
}

export function fetchFormSchema(id: number): Promise<string> {
  return api.get<string>(`/model/form/${id}/schema`)
}

export function createForm(entityId: number, payload: Record<string, unknown>): Promise<number> {
  return api.post<number>(`/model/form?entityId=${entityId}`, payload)
}

export function updateForm(id: number, payload: Record<string, unknown>): Promise<void> {
  return api.put<void>(`/model/form/${id}`, payload)
}

export function updateFormStatus(id: number, status: number): Promise<void> {
  return api.put<void>(`/model/form/${id}/status?status=${status}`)
}

export function deleteForm(id: number): Promise<void> {
  return api.delete<void>(`/model/form/${id}`)
}