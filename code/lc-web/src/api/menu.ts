import { api } from './request'

export interface MenuNode {
  id: number
  code: string
  name: string
  icon?: string
  path?: string
  type: 'DIR' | 'PAGE'
  sort: number
  children: MenuNode[]
}

export function fetchMenuTree(): Promise<MenuNode[]> {
  return api.get<MenuNode[]>('/base/menu/tree')
}