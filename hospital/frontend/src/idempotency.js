import { reactive, ref } from 'vue'
import { ElMessageBox } from 'element-plus'

/** 生成一次用户动作的幂等键（优先 UUID；不可用时退化为时间戳 + 随机数）。 */
export function newKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return 'k-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 12)
}

/**
 * 创建类动作：一次用户动作一个 Idempotency-Key。
 * - 同一动作内重复点击由 in-flight 直接拦截，不会发出第二个请求；
 * - 业务校验失败 / 网络超时保留原 key，重试时复用（后端据此回放首次成功响应）；
 * - 只有成功后才清空 key，下一次用户动作自动获得新 key。
 */
export function useKeyedAction() {
  const loading = ref(false)
  let key = ''
  let active = false
  // 为本次任务分配或复用同一个键。重复点击返回 skipped，失败保留键，
  // 成功才为下一次操作腾出新键。
  async function run(task) {
    if (active) return { ok: false, skipped: true }
    active = true
    loading.value = true
    const currentKey = key || (key = newKey())
    try {
      const value = await task(currentKey)
      key = ''
      return { ok: true, value }
    } catch (error) {
      return { ok: false, error }
    } finally {
      active = false
      loading.value = false
    }
  }
  // 重新打开表单时放弃上一次操作的键，正在提交的请求仍保留原键。
  function resetKey() {
    if (!active) key = ''
  }
  return { loading, run, resetKey }
}

/**
 * 行级 / 按钮级待处理状态：入口防重 + 为按钮提供 :loading。
 * 任务抛错时由调用方决定是否处理；这里只负责收尾，避免按钮永久 loading。
 */
export function usePending() {
  const pending = reactive({})
  // 查询指定操作是否正在执行，供独立行按钮展示加载状态。
  function isPending(key) {
    return !!pending[key]
  }
  // 只阻止同一键重复执行，其他行仍可操作。返回结果或错误后统一释放占用。
  async function run(key, task) {
    if (pending[key]) return { ok: false, skipped: true }
    pending[key] = true
    try {
      const value = await task()
      return { ok: true, value }
    } catch (error) {
      return { ok: false, error }
    } finally {
      delete pending[key]
    }
  }
  return { pending, isPending, run }
}

/** ElMessageBox 的 reject 只有 cancel / close 代表用户主动关闭。 */
export function isDismiss(error) {
  return error === 'cancel' || error === 'close' ||
    (error && (error.action === 'cancel' || error.action === 'close'))
}

/**
 * 二次确认：用户取消 / 关闭返回 false；其它异常继续抛出，不把真实错误当成“取消”吞掉。
 */
export async function confirmAction(message, title, options = {}) {
  try {
    await ElMessageBox.confirm(message, title, { type: 'warning', ...options })
    return true
  } catch (error) {
    if (isDismiss(error)) return false
    throw error
  }
}

/**
 * 输入原因：用户取消 / 关闭返回 null；其它异常继续抛出。
 */
export async function promptAction(message, title, options = {}) {
  try {
    const { value } = await ElMessageBox.prompt(message, title, options)
    return value
  } catch (error) {
    if (isDismiss(error)) return null
    throw error
  }
}
