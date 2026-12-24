import { createRouter, createWebHashHistory } from 'vue-router'
import { api } from './api'
import { currentUser, canAccess, onSessionExpired } from './session'

const routes = [
  // 各路由在首次进入时按需加载组件，标题和角色信息也用于生成侧栏。
  { path: '/login', component: () => import('./views/Login.vue'), meta: { public: true } },
  { path: '/', redirect: '/stock' },
  // 登录后的默认页面，按仓库和批次查询库存及流水。
  { path: '/stock', component: () => import('./views/Stock.vue'), meta: { title: '库存查询' } },
  // 中心库与管理员可进入入库页面查看到货凭证，具体操作还受后端角色限制。
  { path: '/receipts', component: () => import('./views/Receipts.vue'), meta: { title: '中心库入库', roles: ['CENTRAL', 'ADMIN'] } },
  // 加载请领页面，科室提出需求，中心库审核并按批次发放。
  { path: '/requests', component: () => import('./views/Requests.vue'), meta: { title: '请领与发放' } },
  // 加载调拨明细和验收入口，收发方向由发放或退回类型决定。
  { path: '/transfers', component: () => import('./views/Transfers.vue'), meta: { title: '调拨与验收' } },
  // 加载消耗登记与查询页面，可见范围由登录角色和科室决定。
  { path: '/consumption', component: () => import('./views/Consumption.vue'), meta: { title: '消耗登记' } },
  // 财务与管理员可查看账期和结算信息，确认结算由财务执行。
  { path: '/periods', component: () => import('./views/Periods.vue'), meta: { title: '账期与结算', roles: ['FINANCE', 'ADMIN'] } },
  // 加载耗材和分类目录，查看与编辑权限在页面内分别判断。
  { path: '/catalog', component: () => import('./views/Catalog.vue'), meta: { title: '耗材目录' } },
  { path: '/:pathMatch(.*)*', redirect: '/stock' }
]

const router = createRouter({ history: createWebHashHistory(), routes })

// 4011 会话失效：由 api 层 single-flight 触发，跳登录页并带上 redirect，重新登录后可回到原页面
onSessionExpired(() => {
  const current = router.currentRoute.value
  if (current.path === '/login') return
  const redirect = current.fullPath && current.fullPath !== '/' ? current.fullPath : ''
  router.replace(redirect ? { path: '/login', query: { redirect } } : '/login')
})

// 公开页直接放行。受保护页面先刷新身份，无权限则回库存页，身份失效时跳转登录页。
router.beforeEach(async (to) => {
  if (to.meta.public) return true
  try {
    currentUser.value = await api.me()
    return canAccess(to.meta.roles) ? true : '/stock'
  } catch (e) {
    // 只有 4011/4010 才视为会话失效；网络/500 不误登出，也不清空已登录用户
    if (e && (e.code === 4011 || e.code === 4010)) {
      currentUser.value = {}
      // 首次进入 / 守卫探测到会话失效：静默回登录页；页面内业务请求 4011 才带 redirect
      return { path: '/login' }
    }
    return true
  }
})

export default router
