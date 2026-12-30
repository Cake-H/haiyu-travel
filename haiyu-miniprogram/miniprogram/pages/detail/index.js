const api = require('../../lib/api')
Page({
  data:{current:0},
  slide(e) { this.setData({current:e.detail.current}) },
  thumbnail(e) { this.setData({current:e.currentTarget.dataset.index}) },
  onLoad() {
    const {trip,car} = getApp().globalData
    if (!car || !trip) return wx.switchTab({url:'/pages/home/index'})
    this.setData({trip,car})
    this.media(trip.store.id,car.id)
    if(api.token()) api.get('channel/description',{type:'MODEL',storeId:trip.store.id,item:car.id})
      .then(spec=>this.setData({spec})).catch(()=>{})
  },
  async media(storeId,vehicleId) {
    try {
      const rows=await api.get('media',{storeId,vehicleId})
      const pictures=[...this.data.car.pictures,...rows.filter(m=>m.type===1).map(m=>m.url)]
      const scenes=rows.filter(m=>m.type===2).map(m=>{
        let points=[]
        try {
          const data=JSON.parse(m.hotspots)
          if(Array.isArray(data)) points=data.filter(p=>p && p.label && Number.isFinite(p.x) &&
            Number.isFinite(p.y) && p.x>=0 && p.y>=0 && p.x<=100 && p.y<=100)
        } catch(e) { /* 无热点时仍展示全景 */ }
        return {url:m.url,points}
      })
      this.setData({'car.pictures':[...new Set(pictures)],scenes})
    } catch(e) { api.warn(e) }
  },
  hotspot(e) {
    const {scene,point}=e.currentTarget.dataset
    const info=this.data.scenes[scene].points[point]
    api.info(info.label,info.description || info.label)
  },
  book() { if (api.ensure()) api.go('confirm') },
  preview(e) { wx.previewImage({urls:this.data.car.pictures,current:e.currentTarget.dataset.src}) },
  map() {
    const s = this.data.trip.store
    wx.openLocation({name:s.name,address:s.address,latitude:Number(s.latitude),longitude:Number(s.longitude)})
  },
  call() { wx.makePhoneCall({phoneNumber:this.data.trip.store.phone}) }
})
