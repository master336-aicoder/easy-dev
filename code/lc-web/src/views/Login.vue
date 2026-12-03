<template>
  <div class="login-page">
    <div class="login-brand">
      <div class="brand-inner">
        <div class="brand-logo">LC</div>
        <h1>企业级低代码平台</h1>
        <p>建模、流程、报表一体化，配置即应用</p>
        <ul class="brand-points">
          <li>元数据驱动的表单与视图，改配置不重启</li>
          <li>可视化流程设计，支持会签、退回、加签</li>
          <li>多租户与细粒度权限，满足集团管控</li>
        </ul>
      </div>
    </div>

    <div class="login-panel">
      <div class="panel-inner">
        <h2>账号登录</h2>
        <p class="sub">请使用平台账号登录</p>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="onSubmit">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="账号" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="密码"
              :prefix-icon="Lock"
              show-password
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" class="submit-btn" :loading="loading" @click="onSubmit">
              登 录
            </el-button>
          </el-form-item>
        </el-form>

        <div class="hint">
          <span>默认管理员：admin / Admin@123</span>
          <span>普通用户：zhangsan / User@123</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

const router = useRouter()
const route = useRoute()
const store = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ username: 'admin', password: 'Admin@123' })

const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function onSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await store.login(form.username, form.password)
    ElMessage.success('登录成功')
    const redirect = (route.query.redirect as string) || '/home'
    router.replace(redirect)
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<style scoped lang="scss">
.login-page {
  display: flex;
  height: 100%;
  background: #fff;
}

.login-brand {
  flex: 1.2;
  background: linear-gradient(135deg, #1e3a8a 0%, #2563eb 55%, #3b82f6 100%);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;

  .brand-inner {
    max-width: 460px;
  }

  .brand-logo {
    width: 56px;
    height: 56px;
    border-radius: 14px;
    background: rgba(255, 255, 255, 0.16);
    border: 1px solid rgba(255, 255, 255, 0.3);
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
    font-size: 22px;
    letter-spacing: 1px;
    margin-bottom: 28px;
  }

  h1 {
    font-size: 34px;
    font-weight: 600;
    margin: 0 0 12px;
    letter-spacing: 1px;
  }

  p {
    font-size: 15px;
    opacity: 0.85;
    margin: 0 0 32px;
  }

  .brand-points {
    margin: 0;
    padding: 0;
    list-style: none;

    li {
      position: relative;
      padding-left: 20px;
      margin-bottom: 14px;
      font-size: 14px;
      opacity: 0.92;

      &::before {
        content: '';
        position: absolute;
        left: 0;
        top: 8px;
        width: 6px;
        height: 6px;
        border-radius: 50%;
        background: #93c5fd;
      }
    }
  }
}

.login-panel {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;

  .panel-inner {
    width: 100%;
    max-width: 360px;
  }

  h2 {
    font-size: 24px;
    margin: 0 0 8px;
    color: #1f2329;
  }

  .sub {
    color: #646a73;
    margin: 0 0 28px;
    font-size: 14px;
  }

  .submit-btn {
    width: 100%;
    height: 42px;
    font-size: 15px;
    letter-spacing: 4px;
  }

  .hint {
    margin-top: 12px;
    display: flex;
    flex-direction: column;
    gap: 6px;
    font-size: 12px;
    color: #8f959e;
  }
}

@media (max-width: 900px) {
  .login-brand {
    display: none;
  }
}
</style>