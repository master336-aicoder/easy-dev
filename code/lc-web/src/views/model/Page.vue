<template>
  <div class="page">
    <el-card shadow="never" class="filter-card">
      <div class="toolbar">
        <el-select v-model="appId" placeholder="选择应用" style="width: 200px" @change="onAppChange">
          <el-option v-for="app in apps" :key="app.id" :label="app.name" :value="app.id" />
        </el-select>
        <el-select v-model="entityId" placeholder="选择实体" style="width: 240px" clearable @change="load">
          <el-option v-for="ent in entities" :key="ent.id" :label="`${ent.name}（${ent.code}）`" :value="ent.id" />
        </el-select>
        <el-select v-model="typeFilter" placeholder="全部类型" style="width: 140px" clearable @change="load">
          <el-option label="列表页" value="LIST" />
          <el-option label="表单页" value="FORM" />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索页面编码/名称" style="width: 200px" clearable @keyup.enter="load" />
        <el-button type="primary" @click="load">查询</el-button>
        <div class="spacer" />
        <el-button type="primary" :disabled="!entityId" @click="openCreate">新建页面</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" border>
        <el-table-column label="页面" min-width="220">
          <template #default="{ row }">
            <div class="cell-main">
              <span class="name">{{ row.name }}</span>
              <span class="code">{{ row.code }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.type === 'LIST' ? 'primary' : 'success'" size="small">
              {{ row.type === 'LIST' ? '列表页' : '表单页' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="绑定" min-width="180">
          <template #default="{ row }">
            <span class="binding">{{ bindingText(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-switch :model-value="row.status === 1" @change="(v: boolean) => toggleStatus(row, v)" />
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatTime(row.updatedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">配置</el-button>
            <el-button link type="success" @click="openPreview(row)">预览</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="empty">{{ entityId ? '还没有页面，点右上角新建' : '请选择应用与实体（也可不选实体看全部）' }}</span>
        </template>
      </el-table>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="form.id ? '配置页面' : '新建页面'" size="880px">
      <el-form :model="form" label-width="92px">
        <div class="form-row">
          <el-form-item label="页面编码" required>
            <el-input v-model="form.code" :disabled="!!form.id" placeholder="如 customer_list_page" />
          </el-form-item>
          <el-form-item label="页面名称" required>
            <el-input v-model="form.name" placeholder="如 客户管理" />
          </el-form-item>
          <el-form-item label="页面类型">
            <el-select v-model="form.type" style="width: 130px" @change="onTypeChange">
              <el-option label="列表页" value="LIST" />
              <el-option label="表单页" value="FORM" />
            </el-select>
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item v-if="form.type === 'LIST'" label="绑定视图">
            <el-select v-model="form.viewId" style="width: 260px" clearable placeholder="不绑定则用实体默认视图">
              <el-option v-for="v in views" :key="v.id" :label="v.name" :value="v.id" />
            </el-select>
          </el-form-item>
          <el-form-item :label="form.type === 'FORM' ? '绑定表单' : '录入表单'">
            <el-select v-model="form.formId" style="width: 260px" clearable :placeholder="form.type === 'FORM' ? '表单页必须绑定' : '新增/编辑时使用'">
              <el-option v-for="f in forms" :key="f.id" :label="`${f.name}（${f.mode}）`" :value="f.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="form.remark" style="width: 220px" placeholder="选填" />
          </el-form-item>
        </div>
      </el-form>

      <el-tabs v-model="tab">
        <el-tab-pane label="页面配置" name="config">
          <el-form label-width="110px" class="cfg-form">
            <el-form-item label="页面标题">
              <el-input v-model="config.title" style="width: 280px" placeholder="显示在页面顶部" />
            </el-form-item>
            <el-divider content-position="left">挂到菜单</el-divider>
            <el-form-item label="挂到菜单">
              <el-switch v-model="menuEnabled" />
              <span class="hint-inline">开启后保存页面会在侧边栏生成一条菜单</span>
            </el-form-item>
            <template v-if="menuEnabled">
              <el-form-item label="上级目录">
                <el-tree-select
                  v-model="menuParentId"
                  :data="menuOptions"
                  check-strictly
                  clearable
                  placeholder="不选则挂为一级菜单"
                  style="width: 280px"
                  :props="{ label: 'name', children: 'children' }"
                  node-key="id"
                />
              </el-form-item>
              <el-form-item label="菜单排序">
                <el-input-number v-model="menuSort" :min="0" :max="999" :step="10" />
              </el-form-item>
              <el-form-item label="授权角色">
                <el-select v-model="menuRoleIds" multiple collapse-tags clearable
                           placeholder="不选则仅管理员可见" style="width: 320px">
                  <el-option v-for="r in roleOptions" :key="r.id" :label="`${r.name}（${r.code}）`" :value="r.id" />
                </el-select>
                <span class="hint-inline">管理员始终可见；勾选的角色会同步获得上级目录的访问权限</span>
              </el-form-item>
              <el-form-item label="变更记录">
                <el-button link type="primary" @click="openGrantLogs">查看授权变更记录</el-button>
                <span class="hint-inline">保存页面后记录才会更新</span>
              </el-form-item>
            </template>
            <template v-if="form.type === 'LIST'">
              <el-form-item label="搜索框">
                <el-switch v-model="config.showSearch" />
                <el-input v-model="config.searchPlaceholder" style="width: 220px; margin-left: 12px" placeholder="占位提示" />
              </el-form-item>
              <el-form-item label="新增按钮">
                <el-switch v-model="config.showCreate" />
                <span class="hint-inline">需要绑定录入表单才能新增</span>
              </el-form-item>
              <el-form-item label="行内操作">
                <el-checkbox v-model="config.showEdit">编辑</el-checkbox>
                <el-checkbox v-model="config.showDelete">删除</el-checkbox>
              </el-form-item>
              <el-form-item label="每页条数">
                <el-select v-model="config.pageSize" style="width: 140px">
                  <el-option v-for="n in [10, 20, 50, 100]" :key="n" :label="`${n} 条`" :value="n" />
                </el-select>
              </el-form-item>
            </template>
            <template v-else>
              <el-form-item label="页面宽度">
                <el-input-number v-model="config.width" :min="320" :max="1600" :step="20" />
              </el-form-item>
              <el-form-item label="标签宽度">
                <el-input-number v-model="config.labelWidth" :min="60" :max="300" :step="10" />
              </el-form-item>
              <el-form-item label="提交按钮文案">
                <el-input v-model="config.submitText" style="width: 200px" />
              </el-form-item>
            </template>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="预览" name="preview">
          <div v-loading="previewLoading" class="preview">
            <template v-if="form.type === 'LIST'">
              <div class="preview-toolbar">
                <el-input v-if="config.showSearch" :placeholder="config.searchPlaceholder" disabled style="width: 220px" />
                <el-button v-if="config.showCreate" type="primary" disabled>新增数据</el-button>
              </div>
              <el-table :data="previewRows" border size="small">
                <el-table-column v-for="c in previewColumns" :key="c.field" :prop="c.field" :label="c.label" :width="c.width" show-overflow-tooltip />
                <el-table-column v-if="config.showEdit || config.showDelete" label="操作" width="150">
                  <template #default>
                    <el-button v-if="config.showEdit" link type="primary" disabled>编辑</el-button>
                    <el-button v-if="config.showDelete" link type="danger" disabled>删除</el-button>
                  </template>
                </el-table-column>
                <template #empty><span class="empty">该实体还没有业务数据，列结构如上</span></template>
              </el-table>
            </template>
            <template v-else>
              <div class="preview-form">
                <FormRenderer v-if="formSchema" :schema="formSchema" :model="previewModel" />
                <el-empty v-else description="请先绑定一张表单" :image-size="80" />
              </div>
            </template>
          </div>
        </el-tab-pane>
      </el-tabs>

      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="grantLogVisible" title="菜单授权变更记录" size="720px">
      <div v-loading="grantLogLoading">
        <el-table :data="grantLogs" border size="small">
          <el-table-column prop="createdAt" label="时间" width="160" />
          <el-table-column label="动作" width="110">
            <template #default="{ row }">
              <el-tag :type="actionTagType(row.action)" size="small">{{ actionLabel(row.action) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="变更前角色" min-width="140">
            <template #default="{ row }">{{ roleLabel(row.beforeRoleIds) }}</template>
          </el-table-column>
          <el-table-column label="变更后角色" min-width="140">
            <template #default="{ row }">{{ roleLabel(row.afterRoleIds) }}</template>
          </el-table-column>
          <el-table-column prop="operatorName" label="操作人" width="110" />
          <el-table-column prop="remark" label="说明" min-width="150" show-overflow-tooltip />
          <template #empty><span class="empty">还没有授权变更记录，保存一次页面菜单后会出现</span></template>
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchApps, type AppRow } from '@/api/app'
import { fetchEntities, fetchEntity, type EntityRow } from '@/api/entity'
import { fetchForms, fetchFormSchema, type FormRow } from '@/api/form'
import { fetchView, fetchViews, type ViewRow } from '@/api/view'
import { fetchDataList } from '@/api/runtime'
import { fetchMenuTree, type MenuNode } from '@/api/menu'
import { fetchRoleOptions, type RoleOption } from '@/api/role'
import {
  createPage,
  deletePage,
  fetchDefaultPageConfig,
  fetchMenuGrant,
  fetchMenuGrantLogs,
  fetchPage,
  fetchPages,
  updatePage,
  updatePageStatus,
  type MenuGrantLogRow,
  type PageConfig,
  type PageRow,
  type PageType
} from '@/api/page'
import { useUserStore } from '@/store/user'
import FormRenderer from '@/components/FormRenderer.vue'

const apps = ref<AppRow[]>([])
const entities = ref<EntityRow[]>([])
const views = ref<ViewRow[]>([])
const forms = ref<FormRow[]>([])
const appId = ref<number | null>(null)
const entityId = ref<number | null>(null)
const typeFilter = ref<PageType | ''>('')
const keyword = ref('')
const rows = ref<PageRow[]>([])
const loading = ref(false)

const drawerVisible = ref(false)
const saving = ref(false)
const tab = ref<'config' | 'preview'>('config')
const previewLoading = ref(false)
const previewRows = ref<Record<string, unknown>[]>([])
const previewColumns = ref<{ field: string; label: string; width?: number }[]>([])
const formSchema = ref<unknown>(null)
const previewModel = ref<Record<string, unknown>>({})

const form = reactive<{
  id: number | null
  code: string
  name: string
  type: PageType
  viewId: number | null
  formId: number | null
  remark: string
}>({ id: null, code: '', name: '', type: 'LIST', viewId: null, formId: null, remark: '' })

const config = reactive<PageConfig>({
  title: '',
  showSearch: true,
  searchPlaceholder: '关键字搜索',
  showCreate: true,
  showEdit: true,
  showDelete: true,
  pageSize: 20,
  width: 760,
  labelWidth: 120,
  submitText: '保存'
})

const menuEnabled = ref(false)
const menuParentId = ref<number | null>(null)
const menuSort = ref(90)
const menuTree = ref<MenuNode[]>([])
const menuRoleIds = ref<number[]>([])
const roleOptions = ref<RoleOption[]>([])

const userStore = useUserStore()
const grantLogVisible = ref(false)
const grantLogLoading = ref(false)
const grantLogs = ref<MenuGrantLogRow[]>([])

/** 打开当前页面的授权变更记录（只读）。 */
async function openGrantLogs() {
  if (!form.id) {
    ElMessage.info('请先保存页面，再查看授权记录')
    return
  }
  grantLogVisible.value = true
  grantLogLoading.value = true
  try {
    await loadRoles()
    grantLogs.value = await fetchMenuGrantLogs(form.id)
  } catch (e) {
    grantLogs.value = []
  } finally {
    grantLogLoading.value = false
  }
}

/** 把 "1,2" 形式的角色 id 串翻成角色名，未加载到角色时回退为 id。 */
function roleLabel(ids: string | null) {
  if (!ids) return '—'
  const map = new Map(roleOptions.value.map(r => [String(r.id), r.name]))
  return ids
    .split(',')
    .map(id => map.get(id.trim()) || id.trim())
    .join('、')
}

function actionLabel(action: string) {
  switch (action) {
    case 'MENU_CREATE':
      return '挂菜单'
    case 'MENU_GRANT':
      return '调整授权'
    case 'MENU_HIDE':
      return '菜单隐藏'
    case 'ADMIN_BYPASS':
      return '管理员放行'
    default:
      return action
  }
}

function actionTagType(action: string) {
  if (action === 'ADMIN_BYPASS') return 'warning'
  if (action === 'MENU_HIDE') return 'info'
  return 'success'
}

/** 只保留目录节点，页面/按钮不能当父级。 */
function toDirTree(nodes: MenuNode[]): MenuNode[] {
  const out: MenuNode[] = []
  for (const n of nodes || []) {
    if (n.type !== 'DIR') continue
    out.push({ ...n, children: toDirTree(n.children || []) })
  }
  return out
}

const menuOptions = computed(() => toDirTree(menuTree.value))

const viewName = computed(() => {
  const v = views.value.find(x => x.id === form.viewId)
  return v ? v.name : ''
})
const formName = computed(() => {
  const f = forms.value.find(x => x.id === form.formId)
  return f ? f.name : ''
})

function formatTime(v?: string | null) {
  return v ? String(v).replace('T', ' ').slice(0, 19) : '—'
}

function bindingText(row: PageRow) {
  const parts: string[] = []
  if (row.viewId) parts.push('视图 #' + row.viewId)
  if (row.formId) parts.push('表单 #' + row.formId)
  return parts.length ? parts.join(' / ') : '未绑定'
}

async function loadApps() {
  apps.value = await fetchApps()
  if (!appId.value && apps.value.length) {
    appId.value = apps.value[0].id
    await onAppChange()
  }
}

async function onAppChange() {
  entityId.value = null
  entities.value = appId.value ? await fetchEntities(appId.value) : []
  rows.value = []
  await load()
}

async function load() {
  loading.value = true
  try {
    rows.value = await fetchPages({
      appId: appId.value ?? undefined,
      entityId: entityId.value ?? undefined,
      type: typeFilter.value || undefined,
      keyword: keyword.value || undefined
    })
  } finally {
    loading.value = false
  }
}

async function loadRefs() {
  if (!entityId.value) {
    views.value = []
    forms.value = []
    return
  }
  views.value = await fetchViews(entityId.value)
  forms.value = await fetchForms(entityId.value)
}

async function loadMenuTree() {
  try {
    menuTree.value = await fetchMenuTree()
  } catch (e) {
    menuTree.value = []
  }
}

async function loadRoles() {
  if (roleOptions.value.length) return
  try {
    roleOptions.value = await fetchRoleOptions()
  } catch (e) {
    roleOptions.value = []
  }
}

function applyConfig(text: string | null) {
  const base: PageConfig = {
    title: '', showSearch: true, searchPlaceholder: '关键字搜索', showCreate: true,
    showEdit: true, showDelete: true, pageSize: 20, width: 760, labelWidth: 120, submitText: '保存'
  }
  let parsed: PageConfig = {}
  if (text) {
    try {
      parsed = JSON.parse(text) as PageConfig
    } catch (e) {
      parsed = {}
    }
  }
  Object.assign(config, base, parsed)
  const menu = parsed.menu || {}
  menuEnabled.value = !!menu.enabled
  menuParentId.value = menu.parentId && menu.parentId > 0 ? menu.parentId : null
  menuSort.value = typeof menu.sort === 'number' ? menu.sort : 90
  menuRoleIds.value = Array.isArray(menu.roleIds) ? menu.roleIds.filter((id: unknown) => typeof id === 'number' && id > 0) : []
}

function configJson(): string {
  const payload: PageConfig = { pageVersion: '1.0', title: config.title }
  if (form.type === 'LIST') {
    payload.showSearch = !!config.showSearch
    payload.searchPlaceholder = config.searchPlaceholder || '关键字搜索'
    payload.showCreate = !!config.showCreate
    payload.showEdit = !!config.showEdit
    payload.showDelete = !!config.showDelete
    payload.pageSize = config.pageSize || 20
    const actions: string[] = []
    if (config.showEdit) actions.push('edit')
    if (config.showDelete) actions.push('delete')
    payload.rowActions = actions
  } else {
    payload.width = config.width || 760
    payload.labelWidth = config.labelWidth || 120
    payload.submitText = config.submitText || '保存'
    payload.showFooter = true
  }
  payload.menu = {
    enabled: !!menuEnabled.value,
    parentId: menuParentId.value || 0,
    sort: menuSort.value ?? 90,
    icon: 'Menu',
    roleIds: menuRoleIds.value.slice()
  }
  return JSON.stringify(payload)
}

async function openCreate() {
  if (!entityId.value) return
  form.id = null
  form.code = ''
  form.name = ''
  form.type = 'LIST'
  form.viewId = null
  form.formId = null
  form.remark = ''
  tab.value = 'config'
  await loadRefs()
  await loadMenuTree()
  const def = views.value.find(v => v.isDefault === 1) || views.value[0]
  if (def) form.viewId = def.id
  const createForm = forms.value.find(f => f.mode === 'CREATE')
  if (createForm) form.formId = createForm.id
  applyConfig(await fetchDefaultPageConfig('LIST', '', !!form.formId))
  previewRows.value = []
  previewColumns.value = []
  formSchema.value = null
  drawerVisible.value = true
}

async function openEdit(row: PageRow) {
  const detail = await fetchPage(row.id)
  entityId.value = detail.page.entityId
  await loadRefs()
  await loadMenuTree()
  form.id = detail.page.id
  form.code = detail.page.code
  form.name = detail.page.name
  form.type = detail.page.type
  form.viewId = detail.page.viewId
  form.formId = detail.page.formId
  form.remark = ''
  tab.value = 'config'
  applyConfig(detail.configJson)
  previewRows.value = []
  previewColumns.value = []
  formSchema.value = null
  drawerVisible.value = true
  if (menuEnabled.value) {
    await loadRoles()
    // 以实际授权为准回显：配置里写的角色可能已在角色管理里被改过；ADMIN 是隐含授权，不进选择框
    try {
      const grant = await fetchMenuGrant(row.id)
      if (grant.menuId) {
        const adminId = roleOptions.value.find(r => r.code === 'ADMIN')?.id
        menuRoleIds.value = (grant.roleIds || []).filter(id => id !== adminId)
      }
    } catch (e) {
      /* 回显失败不影响编辑 */
    }
  }
}

async function onTypeChange() {
  if (form.type === 'FORM' && !form.formId) {
    const f = forms.value.find(x => x.mode === 'CREATE')
    if (f) form.formId = f.id
  }
}

async function openPreview(row: PageRow) {
  await openEdit(row)
  tab.value = 'preview'
  await loadPreview()
}

async function loadPreview() {
  if (!entityId.value) return
  previewLoading.value = true
  try {
    if (form.type === 'LIST') {
      const ent = await fetchEntity(entityId.value)
      const cols: { field: string; label: string; width?: number }[] = []
      if (form.viewId) {
        const detail = await fetchView(form.viewId)
        let cfg: { columns?: { field: string; label?: string; visible?: boolean; width?: number }[] } | null = null
        try {
          cfg = detail.configJson ? JSON.parse(detail.configJson) : null
        } catch (e) {
          cfg = null
        }
        for (const c of cfg?.columns || []) {
          if (c.visible === false || c.field === 'id') continue
          const meta = (ent.fields || []).find(f => f.code === c.field)
          cols.push({ field: c.field, label: c.label || meta?.name || c.field, width: c.width })
        }
      }
      if (!cols.length) {
        for (const f of (ent.fields || []).filter(x => x.code !== 'id').slice(0, 6)) {
          cols.push({ field: f.code, label: f.name })
        }
      }
      previewColumns.value = cols
      const page = await fetchDataList(entityId.value, { page: 1, size: Math.min(config.pageSize || 20, 10) })
      previewRows.value = page.rows || []
    } else {
      previewRows.value = []
      if (form.formId) {
        const schema = await fetchFormSchema(form.formId)
        formSchema.value = JSON.parse(schema)
        const ent = await fetchEntity(entityId.value)
        const model: Record<string, unknown> = {}
        for (const f of ent.fields || []) model[f.code] = f.dataType === 'BOOL' ? 0 : ''
        previewModel.value = model
      } else {
        formSchema.value = null
      }
    }
  } catch (e) {
    previewRows.value = []
  } finally {
    previewLoading.value = false
  }
}

watch(tab, value => {
  if (value === 'preview' && drawerVisible.value) loadPreview()
})

async function submit() {
  if (!entityId.value) return
  if (!form.code.trim() || !form.name.trim()) {
    ElMessage.warning('页面编码与名称不能为空')
    return
  }
  if (form.type === 'FORM' && !form.formId) {
    ElMessage.warning('表单页必须绑定一张表单')
    return
  }
  saving.value = true
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      type: form.type,
      viewId: form.viewId,
      formId: form.formId,
      configJson: configJson(),
      remark: form.remark
    }
    if (form.id) {
      await updatePage(form.id, payload)
      ElMessage.success(menuEnabled.value ? '已保存，菜单已同步' : '已保存')
    } else {
      await createPage(entityId.value, payload)
      ElMessage.success(menuEnabled.value ? '已新建，菜单已同步' : '已新建')
    }
    // 授权/菜单变更后即时刷新左侧菜单树，不再要求重新登录
    await userStore.loadMenus()
    drawerVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: PageRow, value: boolean) {
  await updatePageStatus(row.id, value ? 1 : 0)
  row.status = value ? 1 : 0
  ElMessage.success(value ? '已启用' : '已停用')
}

async function remove(row: PageRow) {
  await ElMessageBox.confirm(`确认删除页面「${row.name}」？`, '删除确认', { type: 'warning' })
  await deletePage(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(loadApps)

watch(menuEnabled, v => {
  if (v) {
    if (!menuTree.value.length) loadMenuTree()
    loadRoles()
  }
})
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.filter-card :deep(.el-card__body) { padding: 12px 16px; }
.toolbar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.spacer { flex: 1; }
.cell-main { display: flex; flex-direction: column; line-height: 1.4; }
.cell-main .name { font-weight: 600; }
.cell-main .code { font-family: Consolas, Monaco, monospace; font-size: 12px; color: #8c939d; }
.binding { font-size: 12px; color: #606266; }
.form-row { display: flex; gap: 16px; flex-wrap: wrap; }
.form-row :deep(.el-form-item) { margin-bottom: 10px; }
.cfg-form :deep(.el-form-item) { margin-bottom: 12px; }
.hint-inline { margin-left: 10px; font-size: 12px; color: #8c939d; }
.preview { min-height: 200px; }
.preview-toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.preview-form { max-width: 760px; }
.empty { color: #8c939d; }
</style>