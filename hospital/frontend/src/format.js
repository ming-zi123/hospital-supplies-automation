/** 展示格式化：日期时间、日期、账期、金额、单价。空值统一显示为 '-'。 */

// 将个位数补成两位字符串，供年月日和时分秒拼接使用。
const pad = (n) => String(n).padStart(2, '0')

// 只把未赋值和空字符串当作缺失值，金额为零时仍显示数字。
function empty(v) {
  return v === null || v === undefined || v === ''
}

/** 日期时间统一为 YYYY-MM-DD HH:mm:ss（兼容后端 ISO 的 T 分隔与时间戳）。 */
export function fmtDateTime(value) {
  if (empty(value)) return '-'
  const s = String(value).trim()
  const m = s.match(/^(\d{4}-\d{2}-\d{2})[T ](\d{2}:\d{2})(?::(\d{2}))?/)
  if (m) return `${m[1]} ${m[2]}:${m[3] || '00'}`
  const d = new Date(s)
  if (Number.isNaN(d.getTime())) return s
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ` +
    `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/** 日期统一为 YYYY-MM-DD。 */
export function fmtDate(value) {
  if (empty(value)) return '-'
  const s = String(value).trim()
  const m = s.match(/^(\d{4}-\d{2}-\d{2})/)
  if (m) return m[1]
  const d = new Date(s)
  if (Number.isNaN(d.getTime())) return s
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** 账期统一为 YYYY-MM。 */
export function fmtMonth(value) {
  if (empty(value)) return '-'
  const s = String(value).trim()
  const m = s.match(/^(\d{4}-\d{2})/)
  if (m) return m[1]
  const d = new Date(s)
  if (Number.isNaN(d.getTime())) return s
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}`
}

/** 金额：固定 2 位小数（不加千分位，便于与后端数值逐字比对）。空值返回 '-'。 */
export function fmtMoney(value) {
  if (empty(value)) return '-'
  const n = Number(value)
  if (!Number.isFinite(n)) return String(value)
  return n.toFixed(2)
}

/** 单价：固定 4 位小数。空值返回 '-'。 */
export function fmtPrice(value) {
  if (empty(value)) return '-'
  const n = Number(value)
  if (!Number.isFinite(n)) return String(value)
  return n.toFixed(4)
}
