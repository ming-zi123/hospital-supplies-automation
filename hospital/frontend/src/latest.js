/**
 * 异步读取的“最新者胜”序号守卫。
 *
 * const req = useLatest()
 * async function load() {
 *   const token = req.begin()
 *   const data = await api.xxx()
 *   if (!token.isLatest()) return   // 过期响应直接丢弃，不覆盖更新的结果
 *   rows.value = data
 * }
 *
 * 同一组“单头 + 明细”必须在 isLatest() 通过后成对赋值，避免旧响应的标题配新明细。
 */
export function useLatest() {
  let seq = 0
  // 为一次读取分配递增序号。返回的 isLatest 闭包比较当前序号，阻止旧结果覆盖新结果。
  function begin() {
    const id = ++seq
    return { id, isLatest: () => id === seq }
  }
  // 主动推进序号，使之前发出的请求即使稍后完成也无法通过新旧检查。
  function invalidate() {
    seq++
  }
  return { begin, invalidate }
}
