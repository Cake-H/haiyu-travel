const api = require('../../lib/api')
const form = require('../../lib/forms')
const { money, period } = require('../../lib/trip')

Page({
  openCalendar() { this.setData({ calendarOpen: true }) },
  closeCalendar() { this.setData({ calendarOpen: false }) },
  saveCalendar(e) {
    const { startDate, startTime, endDate, endTime } = e.detail
    this.version = (this.version || 0) + 1
    this.setData({ startDate, startTime, endDate, endTime, calendarOpen: false, result: null })
  },
  data: {
    busy: false, error: '', index: 0,
    states: ['', '待复核', '待补退', '已生效', '已驳回', '已撤回'],
    reason: '', vehicleId: '', actions: [], actionCodes: [], history: []
  },
  photo: form.photo,

  onLoad(options) {
    this.scope = form.query(options)
    form.run(this, async () => {
      const { order } = await api.get(this.scope.storeId ? 'work/order' : 'order', this.scope)
      const staff = !!this.scope.storeId
      const actions = order.status === 4
        ? (staff ? ['续租', '提前还车', '换车'] : ['续租', '提前还车'])
        : (staff && order.status === 3
            ? ['调整日期', '改为送车', '改为到店取车', '取消预订', '换车']
            : ['调整日期', '改为送车', '改为到店取车', '取消预订'])
      const actionCodes = order.status === 4
        ? (staff ? ['EXTEND', 'EARLY', 'SWAP'] : ['EXTEND', 'EARLY'])
        : (staff && order.status === 3
            ? ['DATES', 'DELIVERY', 'PICKUP', 'CANCEL', 'SWAP']
            : ['DATES', 'DELIVERY', 'PICKUP', 'CANCEL'])
      const history = await api.get('change/history', this.scope)
      this.setData({
        staff, order, actions, actionCodes,
        history: history.map(h => ({ ...h, amount: money(h.difference) })),
        startDate: order.start.slice(0, 10), startTime: order.start.slice(11),
        endDate: order.end.slice(0, 10), endTime: order.end.slice(11)
      })
    })
  },
  refreshHistory() {
    form.run(this, async () => {
      const history = await api.get('change/history', this.scope)
      this.setData({ history: history.map(h => ({ ...h, amount: money(h.difference) })) })
    })
  },
  agreement(e) { api.preview(this.scope, 'AGREEMENT', e.currentTarget.dataset.change) },
  withdraw(e) {
    const changeNo = e.currentTarget.dataset.change
    form.run(this, async () => {
      if (!await form.confirm('撤回变更申请', '确认撤回该条尚未审批的变更申请？')) return
      await api.post('change/withdraw', { ...this.scope, changeNo })
      const history = await api.get('change/history', this.scope)
      this.setData({ history: history.map(h => ({ ...h, amount: money(h.difference) })) })
      api.info('已撤回', '变更申请已撤回，原订单保持不变。')
    })
  },
  payChange(e) {
    const changeNo = e.currentTarget.dataset.change
    const revision = Number(e.currentTarget.dataset.revision)
    form.run(this, async () => {
      const data = await api.post('payment/submit', {
        number: this.scope.number, changeRevision: revision, changeNo
      })
      const params = api.parsePayParams(data)
      await new Promise((resolve, reject) => wx.requestPayment({
        timeStamp: String(params.timeStamp), nonceStr: params.nonceStr,
        package: params.package || params.packageValue,
        signType: params.signType, paySign: params.paySign,
        success: resolve, fail: () => reject(new Error('请刷新核对支付状态'))
      }))
      const history = await api.pollUntil(
        () => api.get('change/history', this.scope),
        rows => rows.some(r => r.changeNo === changeNo && (r.paid || r.status === 3)),
        5, 1200
      )
      this.setData({ history: history.map(h => ({ ...h, amount: money(h.difference) })) })
      const matched = history.find(r => r.changeNo === changeNo)
      api.info(
        matched && (matched.paid || matched.status === 3) ? '补款已确认' : '支付结果待确认',
        matched && (matched.paid || matched.status === 3)
          ? '服务端已确认补款状态。'
          : '请以服务端确认后的变更状态为准，可点击“刷新进度”核对。'
      )
    })
  },
  edit(e) {
    this.version = (this.version || 0) + 1
    this.setData({ [e.currentTarget.dataset.key]: e.detail.value, result: null })
  },
  locate() {
    wx.chooseLocation({
      success: async p => {
        const version = this.version = (this.version || 0) + 1
        this.setData({ destination: null, result: null })
        const destination = await api.deliveryPoint(p)
        if (version === this.version) this.setData({ destination })
      }
    })
  },
  preview() {
    form.run(this, async () => {
      const { index, startDate, startTime, endDate, endTime, destination, reason, actionCodes, vehicleId } = this.data
      const dates = period(startDate, startTime, endDate, endTime)
      const code = actionCodes[Number(index)] || 'DATES'
      const action = code === 'DELIVERY' || code === 'PICKUP' ? 'ADDRESS' : code
      if (code === 'DELIVERY' && !destination) throw new Error('请选择送车地址')
      if (code === 'SWAP' && (!/^\d+$/.test(String(vehicleId).trim()) || Number(vehicleId) <= 0)) {
        throw new Error('请填写有效的目标车辆 ID')
      }
      if (!reason.trim()) throw new Error('请填写变更原因')
      this.body = {
        ...this.scope, action, start: dates.start, end: dates.end, reason,
        destination: code === 'DELIVERY' ? destination : null,
        vehicleId: code === 'SWAP' ? Number(vehicleId) : null
      }
      const version = this.version
      const result = await api.post('change/preview', this.body)
      if (version !== this.version) return
      this.setData({ result, total: money(result.total), diff: money(result.difference), penalty: money(result.penalty) })
    })
  },
  submit() {
    form.run(this, async () => {
      const { revision, difference, status } = this.data.result
      const version = this.version
      const text = status === 3 ? '确认变更后原档期将释放。' : '申请将转交复核或补退处理，生效前仍按原订单履约。'
      if (!await form.confirm('确认本次变更', text)) return
      if (version !== this.version) throw new Error('请重新确认变更内容')
      const result = await api.post('change/submit', { ...this.body, revision, difference })
      wx.showModal({ title: this.data.states[result.status] || '已提交', content: text, showCancel: false, success: () => wx.navigateBack() })
    })
  }
})
