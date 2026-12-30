const api = require('../../lib/api')
Page({
  data:{labels:['左前角','右前角','左后角','右后角','仪表盘','客户签字确认单'],
    images:[],files:[],mileage:'',energy:'',checklist:'',busy:false},
  onLoad(options) {
    this.form = { storeId:Number(options.store),taskId:Number(options.task) }
    this.setData({number:decodeURIComponent(options.number)})
  },
  edit(e) { this.setData({[e.currentTarget.dataset.key]:e.detail.value}) },
  photo(e) {
    if(this.data.busy) return
    const slot = e.currentTarget.dataset.index
    wx.chooseMedia({count:1,mediaType:['image'],sourceType:['camera'],sizeType:['compressed'],
      success:({tempFiles})=>{
        const file = tempFiles[0]
        if(file.size>4194304) return api.warn('单张照片不得超过 4 MB')
        this.setData({['images['+slot+']']:file.tempFilePath,['files['+slot+']']:null})
      }
    })
  },
  scan() {
    if(this.data.busy) return
    const {images,mileage,energy,labels,checklist} = this.data
    if(!/^\d{1,9}(\.\d{1,3})?$/.test(mileage)) return api.warn('请填写实际里程')
    if(!/^\d{1,3}$/.test(energy) || Number(energy)>100) return api.warn('请填写 0 至 100 的油量或电量')
    if(!checklist.trim() || labels.some((label,i)=>!images[i])) return api.warn('请补齐随车物品清单、五张照片和客户确认单')
    wx.scanCode({onlyFromCamera:true,scanType:['qrCode'],success:({result})=>{
      if(!/^[a-f0-9]{32}$/.test(result)) return api.warn('请扫描客户订单中的交接码')
      this.submit(result)
    }})
  },
  async submit(token) {
    this.setData({busy:true,error:''})
    try {
      const {images,files,mileage,energy,checklist} = this.data
      const photos = []
      for(let i=0;i<images.length;i++){
        const file = files[i] || await api.upload(images[i],{...this.form,slot:i})
        this.setData({['files['+i+']']:file})
        photos.push(file)
      }
      await api.post('work/handover',{...this.form,photos,mileage:Number(mileage),energy:Number(energy),checklist,token})
      wx.showModal({title:'交接已记录',content:'订单和车辆状态已更新。',showCancel:false,success:()=>wx.navigateBack()})
    } catch(e) { this.setData({error:e.message,busy:false}) }
  }
})
