<template>
  <router-view v-if="$route.meta.public" />
  <el-container v-else class="layout">
    <el-aside width="210px" class="aside">
      <div class="brand">测试版 · 院内耗材</div>
      <el-menu :default-active="$route.path" router class="menu">
        <el-menu-item v-for="route in menu" :key="route.path" :index="route.path">
          {{ route.meta.title }}
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span class="title">{{ $route.meta.title || '' }}</span>
        <span class="user">
          <el-tag size="small" type="info">{{ me.role || '-' }}</el-tag>
          <span class="name">{{ me.displayName || '' }}</span>
          <el-button link type="primary" :loading="loggingOut" @click="logout">退出</el-button>
        </span>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from './api'
import { currentUser as me, canAccess } from './session'

const router = useRouter()
// 只保留有菜单标题且当前角色可访问的路由，登录身份改变时自动重算。
const menu = computed(() => router.getRoutes().filter(r => r.meta.title && canAccess(r.meta.roles)))
const loggingOut = ref(false)

// 防止重复退出。即使服务端请求失败，也在收尾阶段清除本地用户并返回登录页。
async function logout() {
  if (loggingOut.value) return
  loggingOut.value = true
  try {
    await api.logout()
  } catch (e) {
    // 会话已失效或网络异常时也必须在本地退出；错误提示由 api 层统一给出
  } finally {
    me.value = {}
    loggingOut.value = false
    // 无论 logout 成功、4011 还是会话已失效，都清掉本地登录态并回到纯 /login
    router.replace('/login')
  }
}
</script>

<style>
body { margin: 0; font-family: system-ui, -apple-system, "Microsoft YaHei", sans-serif; }
.layout { height: 100vh; }
.aside { background: #1f2d3d; }
.brand { color: #fff; font-size: 15px; padding: 18px 16px; font-weight: 600; letter-spacing: .5px; }
.menu { border-right: none; background: transparent; }
.menu .el-menu-item { color: #c8d3de; }
.menu .el-menu-item:hover { background: #28405a; color: white; }
.menu .el-menu-item.is-active { color: #fff; background: #2b3f56; }
.header { display: flex; align-items: center; justify-content: space-between;
          border-bottom: 1px solid #e6e8eb; background: #fff; }
.title { font-size: 15px; font-weight: 600; color: #303133; }
.user { display: flex; align-items: center; gap: 8px; }
.name { font-size: 13px; color: #606266; }
.main { background: #f3f6f9; padding: 18px; }
@media(max-width:920px){.layout .aside {width:140px!important}.brand{font-size:13px}}
@media(max-width:680px){
.layout{flex-direction:column!important}.layout .aside{width:100%!important;flex-shrink:0}
.brand{display:none}.layout .menu{display:flex;overflow:auto}.layout .menu .el-menu-item{height:42px;padding:0 12px}
.layout .header{height:48px;padding:0 10px}.layout .main{padding:10px}
}
.toolbar { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; margin-bottom: 12px; }
</style>
