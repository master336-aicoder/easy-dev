import { defineStore } from 'pinia'
import { ref } from 'vue'
import { login as loginApi, logout as logoutApi, profile, type UserProfile } from '@/api/auth'
import { fetchMenuTree, type MenuNode } from '@/api/menu'
import { clearToken, getToken, setToken } from '@/api/request'

export const useUserStore = defineStore('user', () => {
  const token = ref<string | null>(getToken())
  const user = ref<UserProfile | null>(null)
  const menus = ref<MenuNode[]>([])

  async function login(username: string, password: string) {
    const result = await loginApi(username, password)
    token.value = result.token
    setToken(result.token)
    user.value = result.user
    await loadMenus()
  }

  async function loadMenus() {
    menus.value = await fetchMenuTree()
  }

  async function loadProfile() {
    user.value = await profile()
  }

  async function logout() {
    try {
      await logoutApi()
    } finally {
      token.value = null
      user.value = null
      menus.value = []
      clearToken()
    }
  }

  return { token, user, menus, login, loadMenus, loadProfile, logout }
})