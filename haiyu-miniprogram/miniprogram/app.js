const api = require('./lib/api')
App({
  onLaunch() { this.sessionReady = api.restore() },
  globalData: { trip: null, car: null, session: 0 }
})
