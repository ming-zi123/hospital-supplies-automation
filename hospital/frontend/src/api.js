import axios from 'axios'
import { ElMessage } from 'element-plus'
import { currentUser, notifySessionExpired } from './session'

const http = axios.create({ baseURL: '/api', timeout: 15000, withCredentials: true })

/** 创建类接口的幂等键请求头；未传 key 时保持旧调用行为（不带该头）。 */
const idemConfig = (key) => (key ? { headers: { 'Idempotency-Key': key } } : {})

let expiredNotified = false
/**
 * 4011 会话失效：single-flight 清空当前用户、只提示一次，并通知路由跳转登录页。
 * 并发多个请求同时 4011 时不会刷出多条提示或重复跳转。
 */
function expireSession() {
  currentUser.value = {}
  if (expiredNotified) return
  expiredNotified = true
  ElMessage.warning({ message: '登录已失效，请重新登录', grouping: true })
  notifySessionExpired()
}

http.interceptors.response.use(
  // 统一拆出成功响应的 data。业务失败时保留错误码并拒绝 Promise，
  // 让表单停止后续的成功处理。
  (resp) => {
    const body = resp.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code !== 0) {
        // 4011=会话失效：页面内业务请求统一清会话并跳登录；
        // 路由守卫的 GET /me 静默失败即可，由 router.beforeEach 跳登录，首屏/切页不弹错误。
        if (body.code === 4011) {
          const url = (resp.config && typeof resp.config.url === 'string') ? resp.config.url : ''
          if (!url.endsWith('/me')) expireSession()
        } else {
          ElMessage.error(body.message || '请求失败')
        }
        const error = new Error(body.message || '请求失败')
        error.code = body.code
        error.business = true
        return Promise.reject(error)
      }
      // 重新登录成功后复位，保证下一次会话失效仍能提示并跳转
      if (resp.config && typeof resp.config.url === 'string' && resp.config.url.endsWith('/login')) {
        expiredNotified = false
      }
      return body.data
    }
    return body
  },
  // 区分超时和其他传输错误，提示后继续抛给调用页，保留重试机会。
  (err) => {
    const message = err && err.code === 'ECONNABORTED'
      ? '请求超时，请稍后重试'
      : ((err && err.message) || '网络错误')
    ElMessage.error(message)
    return Promise.reject(err)
  }
)

export const api = {
  // 认证与基础资料
  // 提交登录名和口令，服务端建立会话并返回过滤后的用户信息。
  login: (loginName, password) => http.post('/login', { loginName, password }),
  // 使当前登录会话失效，页面在退出流程中清理本地身份。
  logout: () => http.post('/logout'),
  // 读取当前会话的用户资料，供路由守卫刷新菜单和角色权限。
  me: () => http.get('/me'),
  // 读取当前用户可见的仓库，填充库存查询的仓库选项。
  warehouses: () => http.get('/warehouses'),
  // 获取科室档案，供需要展示科室编号和名称的页面使用。
  departments: () => http.get('/departments'),

  // 目录
  // 以分类主键区分新增与修改，更新时在路径中指定目标分类。
  saveCategory: (row) => row.id ? http.put('/item-categories/' + row.id, row) : http.post('/item-categories', row),
  // 提交耗材表单，有主键就更新原档案，否则创建新档案。
  saveItem: (row) => row.id ? http.put('/items/' + row.id, row) : http.post('/items', row),
  // 查询耗材分类，为目录维护提供分类选择项。
  categories: () => http.get('/item-categories'),
  // 传入关键字、启用状态等筛选条件，获取耗材列表。
  items: (params) => http.get('/items', { params }),
  // 通过查询参数切换启停状态，保留历史单据对耗材的引用。
  setItemStatus: (id, status) => http.post(`/items/${id}/status`, null, { params: { status } }),

  // 库存
  // 查询中心库入库单列表，供选择单据查看或过账。
  receipts: () => http.get('/receipts'),
  // 提交供应商单号和批次数组，以幂等键标识同一次建单操作。
  createReceipt: (body, key) => http.post('/receipts', body, idemConfig(key)),
  // 按入库单主键读取单头与批次明细，供过账前核实。
  receipt: (id) => http.get(`/receipts/${id}`),
  // 确认库中已保存的入库批次，由后端增加余额并记录入库流水。
  postReceipt: (id) => http.post(`/receipts/${id}/post`),
  // 按仓库、耗材和可用性筛选仓库与批次的现存量。
  balances: (params) => http.get('/stock-balances', { params }),
  // 按仓库和批次查询出入库历史，解释余额的变化来源。
  movements: (params) => http.get('/stock-movements', { params }),

  // 请领与调拨
  // 按筛选条件读取权限范围内的请领单。
  requests: (params) => http.get('/requests', { params }),
  // 获取请领明细及履行数量，为审核、拆批发放提供依据。
  request: (id) => http.get(`/requests/${id}`),
  // 将耗材和申请量组成草稿，科室与申请人由后端从会话取得。
  createRequest: (lines, key) => http.post('/requests', { lines }, idemConfig(key)),
  // 将草稿提交审核，此步骤不发放实物。
  submitRequest: (id) => http.post(`/requests/${id}/submit`),
  // 按请领明细主键提交逐行核准量和整单审核意见。
  approveRequest: (id, lines, note) => http.post(`/requests/${id}/approve`, { lines, note }),
  // 传递关单原因，结束剩余需求并保留已经发生的发放记录。
  closeRequest: (id, reason) => http.post(`/requests/${id}/close`, null, { params: { reason } }),
  // 按状态查询可见的发放、退回调拨单。
  transfers: (params) => http.get('/transfers', { params }),
  // 按调拨主键查看收发仓库、批次和数量。
  transfer: (id) => http.get(`/transfers/${id}`),
  // 把请领单和选定的批次关联起来，创建待过账发放单。
  createIssue: (requestId, lines, key) => http.post('/transfers', { requestId, lines }, idemConfig(key)),
  // 确认发放或退回，后端按调拨方向同步更新两库并登记流水。
  postTransfer: (id) => http.post(`/transfers/${id}/post`),
  // 取消待处理调拨，释放对应的待处理占用，不产生库存流水。
  cancelTransfer: (id) => http.post(`/transfers/${id}/cancel`),
  // 获取本科室可追溯的原发放明细及各行剩余可退数量。
  returnableLines: () => http.get('/returnable-lines'),
  // 按原发放明细和本次退回量建单，待中心库验收后再变更库存。
  createReturn: (lines, key) => http.post('/returns', { lines }, idemConfig(key)),

  // 消耗
  // 按条件读取消耗单，区分待确认、已过账、已取消和已作废记录。
  consumptions: (params) => http.get('/consumptions', { params }),
  // 查询消耗单头与批次明细，展示过账时保存的计价信息。
  consumption: (id) => http.get(`/consumptions/${id}`),
  // 提交本科室所用批次和数量，生成待确认消耗单。
  createConsumption: (lines, key) => http.post('/consumptions', { lines }, idemConfig(key)),
  // 确认消耗，按批次扣库存并将费用归入开放账期。
  postConsumption: (id) => http.post(`/consumptions/${id}/post`),
  // 撤销尚未过账的申请，不产生冲回流水。
  cancelConsumption: (id) => http.post(`/consumptions/${id}/cancel`),
  // 记录作废原因，请求后端校验账期并按原批次冲回已扣数量。
  voidConsumption: (id, reason) => http.post(`/consumptions/${id}/void`, null, { params: { reason } }),

  // 账期与结算
  // 读取账期及其状态，供判断关账和结算操作是否可用。
  periods: () => http.get('/periods'),
  // 以年月为参数创建开放账期，幂等键随请求头发送。
  createPeriod: (month, key) => http.post('/periods', null, { params: { month }, ...idemConfig(key) }),
  // 关闭指定账期，冻结该期消耗，正式结算另行确认。
  closePeriod: (id) => http.post(`/periods/${id}/close`),
  // 读取待结算明细和金额合计，预览本身不生成结算凭证。
  previewSettlement: (id) => http.get(`/periods/${id}/preview`),
  // 在已关闭的账期生成结算单及消耗明细关联。
  confirmSettlement: (id) => http.post(`/periods/${id}/settlement`),
  // 按账期读取已确认的结算凭证，追溯已纳入的消耗明细。
  settlement: (id) => http.get(`/periods/${id}/settlement`)
}

export default http
