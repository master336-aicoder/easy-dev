import http from './request'

export interface UserProfile {
  id: number
  username: string
  displayName: string
  tenantId: number
  deptId: number
  deptName: string
  roles: string[]
}

export interface LoginResult {
  token: string
  expiresIn: number
  user: UserProfile
}

export function login(username: string, password: string): Promise<LoginResult> {
  return http.post('/auth/login', { username, password })
}

export function logout(): Promise<void> {
  return http.post('/auth/logout')
}

export function profile(): Promise<UserProfile> {
  return http.get('/auth/profile')
}