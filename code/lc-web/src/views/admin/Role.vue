<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">角色管理</h2>
        <p class="page-desc">维护角色与数据范围，并为角色分配可访问的菜单与按钮权限</p>
      </div>
      <div class="page-actions">
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon> 新增角色
        </el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="code" label="角色编码" width="140" />
      <el-table-column prop="name" label="角色名称" width="160" />
      <el-table-column label="数据范围" width="140">
        <template #default="{ row }">
          <el-tag size="small" type="info">{{ scopeText(row.dataScope) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="memberCount" label="成员数" width="90" align="center" />
      <el-table-column prop="menuCount" label="授权菜单" width="100" align="center" />
      <el-table-column prop="remark" label="备注" min-width="160">
        <template #default="{ row }">{{ row.remark || '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="success" @click="openAssign(row)">分配权限</el-button>
          <el-button link type="danger" :disabled="row.code === 'ADMIN'" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑角色' : '新增角色'" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" :disabled="form.code === 'ADMIN'" placeholder="如 AUDITOR" />
        </el-form-item>
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" placeholder="如 审计员" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option :value="1" label="仅本人" />
            <el-option :value="2" label="本部门" />
            <el-option :value="3" label="本部门及下级" />
            <el-option :value="4" label="全部数据" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="assignVisible" :title="`分配权限 - ${assignRole?.name || ''}`" size="420px">
      <div class="assign-tip">勾选菜单与按钮，父级目录会自动带上。</div>
      <el-tree
        ref="treeRef"
        :data="menuTree"
        node-key="id"
        show-checkbox
        default-expand-all
        :props="{ label: 'name', children: 'children' }"
        class="menu-tree"
      />
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAssign">保存权限</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  assignRoleMenus,
  createRole,
  deleteRole,
  fetchMenuTree,
  fetchRoleMenus,
  fetchRoles,
  updateRole,
  type MenuNode,
  type RoleRow
} from '@/api/role'

const loading = ref(false)
const saving = ref(false)
const rows = ref<RoleRow[]>([])
const menuTree = ref<MenuNode[]>([])
const dialogVisible = ref(false)
const assignVisible = ref(false)
const assignRole = ref<RoleRow | null>(null)
const formRef = ref<FormInstance>()
const treeRef = ref()

const form = reactive({
  id: 0,
  code: '',
  name: '',
  dataScope: 1,
  remark: ''
})

const rules = {
  code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
}

function scopeText(scope: number) {
  return ({ 1: '仅本人', 2: '本部门', 3: '本部门及下级', 4: '全部数据' } as Record<number, string>)[scope] || '—'
}

async function load() {
  loading.value = true
  try {
    rows.value = await fetchRoles()
  } finally {
    loading.value = false
  }
}

function reset() {
  form.id = 0
  form.code = ''
  form.name = ''
  form.dataScope = 1
  form.remark = ''
  formRef.value?.clearValidate()
}

function openCreate() {
  reset()
  dialogVisible.value = true
}

function openEdit(row: RoleRow) {
  reset()
  form.id = row.id
  form.code = row.code
  form.name = row.name
  form.dataScope = row.dataScope || 1
  form.remark = row.remark || ''
  dialogVisible.value = true
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = {
      code: form.code,
      name: form.name,
      dataScope: form.dataScope,
      remark: form.remark
    }
    if (form.id) {
      await updateRole(form.id, payload)
      ElMessage.success('已保存')
    } else {
      await createRole(payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row: RoleRow) {
  await ElMessageBox.confirm(`确认删除角色「${row.name}」？`, '提示', { type: 'warning' })
  await deleteRole(row.id)
  ElMessage.success('已删除')
  await load()
}

async function openAssign(row: RoleRow) {
  assignRole.value = row
  if (!menuTree.value.length) {
    menuTree.value = await fetchMenuTree()
  }
  const checked = await fetchRoleMenus(row.id)
  assignVisible.value = true
  await new Promise(resolve => setTimeout(resolve, 60))
  treeRef.value?.setCheckedKeys(checked, false)
}

async function submitAssign() {
  if (!assignRole.value) return
  const tree = treeRef.value
  const checked: number[] = tree.getCheckedKeys()
  const half: number[] = tree.getHalfCheckedKeys()
  saving.value = true
  try {
    await assignRoleMenus(assignRole.value.id, [...half, ...checked])
    ElMessage.success('权限已保存，相关用户下次进入即生效')
    assignVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.menu-tree {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 8px;
}

.assign-tip {
  margin-bottom: 10px;
  font-size: 13px;
  color: #6b7280;
}
</style>
