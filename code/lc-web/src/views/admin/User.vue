<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">用户管理</h2>
        <p class="page-desc">维护账号、所属部门与角色，停用后不可登录</p>
      </div>
      <div class="page-actions">
        <el-input
          v-model="keyword"
          placeholder="账号 / 姓名 / 手机号"
          clearable
          style="width: 220px"
          @keyup.enter="reload"
          @clear="reload"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button @click="reload">查询</el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon> 新增用户
        </el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe size="default">
      <el-table-column prop="username" label="账号" width="130" />
      <el-table-column prop="displayName" label="姓名" width="120" />
      <el-table-column prop="deptName" label="部门" width="140">
        <template #default="{ row }">{{ row.deptName || '—' }}</template>
      </el-table-column>
      <el-table-column prop="roleNames" label="角色" min-width="140">
        <template #default="{ row }">
          <el-tag v-for="name in splitNames(row.roleNames)" :key="name" size="small" class="tag-gap">{{ name }}</el-tag>
          <span v-if="!row.roleNames">—</span>
        </template>
      </el-table-column>
      <el-table-column prop="mobile" label="手机号" width="130">
        <template #default="{ row }">{{ row.mobile || '—' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-switch
            :model-value="row.status === 1"
            :loading="row._busy"
            @change="(v: boolean) => toggleStatus(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="lastLoginAt" label="最后登录" width="170">
        <template #default="{ row }">{{ formatTime(row.lastLoginAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="warning" @click="openReset(row)">重置密码</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="page-foot">
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="load"
        @size-change="reload"
      />
    </div>

    <el-dialog v-model="formVisible" :title="editingId ? '编辑用户' : '新增用户'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" :disabled="!!editingId" placeholder="登录账号，创建后不可修改" />
        </el-form-item>
        <el-form-item label="姓名" prop="displayName">
          <el-input v-model="form.displayName" placeholder="真实姓名" />
        </el-form-item>
        <el-form-item label="所属部门" prop="deptId">
          <el-tree-select
            v-model="form.deptId"
            :data="deptTree"
            :props="{ label: 'name', value: 'id', children: 'children' }"
            node-key="id"
            check-strictly
            default-expand-all
            placeholder="选择部门"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="角色" prop="roleIds">
          <el-select v-model="form.roleIds" multiple placeholder="选择角色" style="width: 100%">
            <el-option v-for="r in roleOptions" :key="r.id" :label="r.name" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.mobile" placeholder="选填" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" placeholder="选填" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="6~64 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetVisible" title="重置密码" width="420px" destroy-on-close>
      <p class="reset-tip">将重置账号「{{ currentRow?.displayName }}」的登录密码，并解除锁定状态。</p>
      <el-input v-model="newPassword" type="password" show-password placeholder="新密码，6~64 位" />
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  changeUserStatus,
  createUser,
  fetchDeptTree,
  fetchRoleOptions,
  fetchUsers,
  resetUserPassword,
  updateUser,
  type DeptNode,
  type RoleOption,
  type UserRow
} from '@/api/user'

const loading = ref(false)
const saving = ref(false)
const rows = ref<UserRow[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')

const deptTree = ref<DeptNode[]>([])
const roleOptions = ref<RoleOption[]>([])

const formVisible = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive({
  username: '',
  displayName: '',
  deptId: null as number | null,
  roleIds: [] as number[],
  mobile: '',
  email: '',
  password: ''
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  displayName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  deptId: [{ required: true, message: '请选择部门', trigger: 'change' }],
  password: [{ required: true, min: 6, max: 64, message: '密码长度 6~64 位', trigger: 'blur' }]
}

const resetVisible = ref(false)
const currentRow = ref<UserRow | null>(null)
const newPassword = ref('')

function splitNames(value: string | null): string[] {
  return value ? value.split(',') : []
}

function formatTime(value: string | null): string {
  if (!value) return '—'
  return value.replace('T', ' ').slice(0, 16)
}

async function load() {
  loading.value = true
  try {
    const data = await fetchUsers(pageNum.value, pageSize.value, keyword.value.trim())
    rows.value = data.rows
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function reload() {
  pageNum.value = 1
  load()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { username: '', displayName: '', deptId: null, roleIds: [], mobile: '', email: '', password: '' })
  formVisible.value = true
}

function openEdit(row: UserRow) {
  editingId.value = row.id
  Object.assign(form, {
    username: row.username,
    displayName: row.displayName,
    deptId: row.deptId,
    roleIds: roleIdsOf(row),
    mobile: row.mobile ?? '',
    email: row.email ?? '',
    password: ''
  })
  formVisible.value = true
}

function roleIdsOf(row: UserRow): number[] {
  const codes = splitNames(row.roleCodes)
  return roleOptions.value.filter((r) => codes.includes(r.code)).map((r) => r.id)
}

async function submitForm() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    if (editingId.value) {
      await updateUser(editingId.value, {
        displayName: form.displayName,
        deptId: form.deptId,
        mobile: form.mobile,
        email: form.email,
        roleIds: form.roleIds
      })
      ElMessage.success('已保存')
    } else {
      await createUser({ ...form })
      ElMessage.success('已创建')
    }
    formVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: UserRow, enabled: boolean) {
  row._busy = true
  try {
    await changeUserStatus(row.id, enabled)
    row.status = enabled ? 1 : 0
    ElMessage.success(enabled ? '已启用' : '已停用')
  } finally {
    row._busy = false
  }
}

function openReset(row: UserRow) {
  currentRow.value = row
  newPassword.value = ''
  resetVisible.value = true
}

async function submitReset() {
  if (!currentRow.value) return
  if (newPassword.value.length < 6) {
    ElMessage.warning('密码长度至少 6 位')
    return
  }
  saving.value = true
  try {
    await resetUserPassword(currentRow.value.id, newPassword.value)
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  const [depts, roles] = await Promise.all([fetchDeptTree(), fetchRoleOptions()])
  deptTree.value = depts
  roleOptions.value = roles
  await load()
})
</script>

<style scoped>
.page {
  padding: 20px 24px;
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  margin-bottom: 16px;
  gap: 16px;
  flex-wrap: wrap;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: #1f2937;
}

.page-desc {
  margin: 4px 0 0;
  font-size: 13px;
  color: #6b7280;
}

.page-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.page-foot {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.tag-gap {
  margin-right: 6px;
}

.reset-tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: #6b7280;
}
</style>