import { api } from './request'

export interface DictItem {
  id: number
  typeCode: string
  label: string
  value: string
  sort: number
}

export interface DictType {
  id: number
  code: string
  name: string
  remark: string | null
  itemCount: number
  createdAt: string | null
}

export function fetchDictTypes(): Promise<DictType[]> {
  return api.get<DictType[]>('/base/dict/types')
}

export function createDictType(payload: Record<string, unknown>): Promise<number> {
  return api.post<number>('/base/dict/types', payload)
}

export function updateDictType(id: number, payload: Record<string, unknown>): Promise<void> {
  return api.put<void>(`/base/dict/types/${id}`, payload)
}

export function deleteDictType(id: number): Promise<void> {
  return api.delete<void>(`/base/dict/types/${id}`)
}

export function fetchDictItems(typeCode: string): Promise<DictItem[]> {
  return api.get<DictItem[]>('/base/dict/items', { params: { typeCode } })
}

export function createDictItem(payload: Record<string, unknown>): Promise<number> {
  return api.post<number>('/base/dict/items', payload)
}

export function updateDictItem(id: number, payload: Record<string, unknown>): Promise<void> {
  return api.put<void>(`/base/dict/items/${id}`, payload)
}

export function deleteDictItem(id: number): Promise<void> {
  return api.delete<void>(`/base/dict/items/${id}`)
}
