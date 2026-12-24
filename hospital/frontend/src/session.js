import { ref } from 'vue'

export const currentUser = ref({})
// 未配置角色限制时允许访问，否则检查当前用户是否在允许列表内。接口权限仍由服务端判定。
export const canAccess = roles => !roles || roles.includes(currentUser.value.role)

let sessionExpiredHandler = null

/** 由 router 注册：收到 4011 会话失效通知后跳转登录页（带 redirect）。 */
export function onSessionExpired(handler) {
  sessionExpiredHandler = handler
}

/** api 层在 4011 时调用：清空当前用户并通知路由（single-flight 由 api 层保证）。 */
export function notifySessionExpired() {
  currentUser.value = {}
  if (typeof sessionExpiredHandler === 'function') sessionExpiredHandler()
}
