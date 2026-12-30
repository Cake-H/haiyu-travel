const api = require('../lib/api')
Component({
  data: { active: 0 },
  methods: {
    orders() { if (api.ensure()) api.go('orders') },
    change(e) {
      wx.switchTab({ url: '/pages/' + e.currentTarget.dataset.name + '/index' })
    }
  }
})
