<template>
  <div class="login-wrap">
    <el-card class="login-card">
      <h2>医院耗材院内供应链管理系统</h2>
      <p class="sub">软件测试课设 · 独立测试库</p>
      <el-form :model="form" label-width="72px" @submit.prevent="doLogin">
        <el-form-item label="账号">
          <el-input v-model="form.loginName" placeholder="gk_user / ck_admin / finance"
                    autocomplete="username" @keyup.enter="doLogin" />
        </el-form-item>
        <el-form-item label="口令">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入本机演示口令"
                    autocomplete="current-password" @keyup.enter="doLogin" />
        </el-form-item>
        <el-button type="primary" style="width:100%" :loading="loading" @click="doLogin">登录</el-button>
      </el-form>
      <div class="hint">
        <div>科室请领员 gk_user / 中心库 ck_admin / 财务 finance / 管理员 admin</div>
        <div>演示口令由测试程序在本机首次启动时生成</div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const router = useRouter()
const route = useRoute()
const loading = ref(false)
const form = reactive({ loginName: 'gk_user', password: '' })

// 只接受以单斜杠开头且不指向登录页的回跳路径，其余情况使用库存页。
function targetPath() {
  const redirect = route.query.redirect
  if (typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//') &&
      !redirect.startsWith('/login')) {
    return redirect
  }
  return '/stock'
}

// 阻止重复提交登录表单，成功后替换当前路由，失败后恢复按钮以便重试。
async function doLogin() {
  if (loading.value) return
  loading.value = true
  try {
    const user = await api.login(form.loginName, form.password)
    ElMessage.success('欢迎，' + user.displayName)
    router.replace(targetPath())
  } catch (e) {
    // 账号/口令错误等提示由 api 层统一给出，保留在登录页便于重试
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap { height: 100vh; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #1f2d3d, #35506e); }
.login-card { width: 420px; padding: 8px 12px; }
h2 { margin: 8px 0 4px; font-size: 19px; color: #303133; }
.sub { margin: 0 0 18px; font-size: 12px; color: #909399; }
.hint { margin-top: 14px; font-size: 12px; color: #909399; line-height: 1.7; }
</style>
