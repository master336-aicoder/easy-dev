import { createRouter, createWebHashHistory, type RouteRecordRaw } from 'vue-router'
import { getToken } from '@/api/request'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    component: () => import('@/layout/MainLayout.vue'),
    redirect: '/home',
    children: [
      { path: 'home', name: 'Home', component: () => import('@/views/Home.vue') },
      { path: 'run/todo', name: 'Todo', component: () => import('@/views/Placeholder.vue'), meta: { title: '我的待办' } },
      { path: 'run/done', name: 'Done', component: () => import('@/views/Placeholder.vue'), meta: { title: '我的已办' } },
      { path: 'run/start', name: 'Start', component: () => import('@/views/Placeholder.vue'), meta: { title: '发起流程' } },
      { path: 'run/cc', name: 'Cc', component: () => import('@/views/Placeholder.vue'), meta: { title: '抄送我的' } },
      { path: 'design/app', name: 'DesignApp', component: () => import('@/views/model/App.vue'), meta: { title: '应用管理' } },
      { path: 'design/module', name: 'DesignModule', component: () => import('@/views/model/Module.vue'), meta: { title: '模块管理' } },
      { path: 'design/entity', name: 'DesignEntity', component: () => import('@/views/model/Entity.vue'), meta: { title: '数据建模' } },
      { path: 'design/form', name: 'DesignForm', component: () => import('@/views/model/Form.vue'), meta: { title: '表单设计' } },
      { path: 'design/data', name: 'DesignData', component: () => import('@/views/runtime/Data.vue'), meta: { title: '数据管理' } },
      { path: 'design/view', name: 'DesignView', component: () => import('@/views/model/View.vue'), meta: { title: '视图设计' } },
      { path: 'design/page', name: 'DesignPage', component: () => import('@/views/model/Page.vue'), meta: { title: '页面设计' } },
      { path: 'design/flow', name: 'DesignFlow', component: () => import('@/views/Placeholder.vue'), meta: { title: '流程设计' } },
      { path: 'page/:code', name: 'RuntimePage', component: () => import('@/views/runtime/PageView.vue'), meta: { title: '页面' } },
      { path: 'report/board', name: 'ReportBoard', component: () => import('@/views/Placeholder.vue'), meta: { title: '我的看板' } },
      { path: 'admin/org', name: 'AdminOrg', component: () => import('@/views/admin/Dept.vue'), meta: { title: '组织架构' } },
      { path: 'admin/user', name: 'AdminUser', component: () => import('@/views/admin/User.vue'), meta: { title: '用户管理' } },
      { path: 'admin/role', name: 'AdminRole', component: () => import('@/views/admin/Role.vue'), meta: { title: '角色权限' } },
      { path: 'admin/dict', name: 'AdminDict', component: () => import('@/views/admin/Dict.vue'), meta: { title: '数据字典' } },
      { path: 'admin/log', name: 'AdminLog', component: () => import('@/views/admin/Log.vue'), meta: { title: '操作日志' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/home' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to) => {
  if (to.meta.public) {
    return true
  }
  if (!getToken()) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router