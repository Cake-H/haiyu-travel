const api = require('./api')
function edit(e) {
  this.setData({[e.currentTarget.dataset.key]: e.detail.value})
}
async function run(page, action) {
  if (page.data.busy) return
  page.setData({busy:true,error:''})
  try { await action() }
  catch(e) { page.setData({error:e.message || '提交失败，请核对信息'}) }
  finally { page.setData({busy:false}) }
}
function photo(index) {
  const self = this
  const key = index.currentTarget.dataset.key || 'photo'
  wx.chooseMedia({count:1,mediaType:['image'],sizeType:['compressed'],sourceType:['camera','album'],
    success:res=>run(self,async()=>{
      const id = await api.upload(res.tempFiles[0].tempFilePath,{},'fleet/attachment')
      self.setData({[key]:id})
    })})
}
function query(options) {
  return {number:decodeURIComponent(options.number||''),...(options.store?{storeId:Number(options.store)}:{})}
}
function confirm(title, content) {
  return new Promise(resolve=>wx.showModal({title,content,confirmColor:'#88601e',
    success:r=>resolve(r.confirm),fail:()=>resolve(false)}))
}
function utc(date,time) {
  const value = new Date(date+'T'+time+':00')
  if (!Number.isFinite(value.getTime())) throw new Error('请核对日期和时间')
  return value.toISOString().slice(0,19)
}
function cent(value) {
  if (!/^(0|[1-9]\d{0,5})(\.\d{1,2})?$/.test(String(value))) throw new Error('金额请填写元，最多两位小数')
  const [whole, fraction=''] = String(value).split('.')
  return Number(whole)*100+Number(fraction.padEnd(2,'0'))
}
module.exports = {edit,run,photo,query,confirm,utc,cent}
