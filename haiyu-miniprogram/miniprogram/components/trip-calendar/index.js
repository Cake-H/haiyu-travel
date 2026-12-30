const {week, summary, monthGrid, selectDay, validate, shift, pad, wallTime} = require('../../lib/calendar')

Component({
  options:{styleIsolation:'apply-shared'},
  properties:{
    startDate:String, endDate:String, startTime:String, endTime:String,
    mode:{type:String,value:'rental'}, locked:Boolean, zone:String, initialPart:String
  },
  data:{
    week, spans:[1,2,3,7],
    hours:Array.from({length:24},(_,i)=>pad(i)),
    minutes:Array.from({length:60},(_,i)=>pad(i))
  },
  lifetimes:{
    attached() {
      const {startDate,endDate,startTime,endTime,mode,locked} = this.data
      const labels = {rental:['取车','还车'],transfer:['出发','到达'],aftercare:['发生','截止']}[mode]
      const today = wallTime(new Date(),this.data.zone).slice(0,10)
      const minimum = locked ? startDate : mode==='aftercare' ? '' : today
      const active = locked || this.data.initialPart==='end' ? 'end' : 'start'
      this.setData({labels,minimum,today,active,
        draft:{startDate,endDate,startTime:startTime.slice(0,5),endTime:endTime.slice(0,5)}})
      this.render((active==='end'?endDate:startDate).slice(0,7))
    }
  },
  methods:{
    stop() {},
    close() { this.triggerEvent('close') },
    render(month = this.data.month) {
      const {draft,minimum,today,locked,mode,active} = this.data
      const {when,message} = validate(draft,mode==='rental',locked,new Date(),this.data.zone)
      const clock = draft[active+'Time'].split(':')
      this.setData({month,monthLabel:month.slice(0,4)+'年 '+Number(month.slice(5))+'月',
        calendar:monthGrid(month,draft,minimum,today), parts:summary(draft),
        days:when ? when.days : 0, message:message || '', hour:clock[0], minute:clock[1],
        prev:!minimum || minimum.slice(0,7)<month})
    },
    move(e) {
      const step = Number(e.currentTarget.dataset.step)
      if (step < 0 && !this.data.prev) return
      this.render(shift(this.data.month+'-01',0,step).slice(0,7))
    },
    focusPart(e) {
      const {part,clock} = e.currentTarget.dataset
      if (part==='start' && this.data.locked) return
      const date = this.data.draft[part+'Date']
      this.setData({active:part,clock:!!clock})
      this.render(date ? date.slice(0,7) : this.data.month)
    },
    pick(e) {
      const {draft,active,minimum,locked} = this.data
      const key = e.currentTarget.dataset.day
      if (!key || key < minimum) return
      this.setData(selectDay(draft,active,key,locked))
      this.render()
    },
    span(e) {
      const d = this.data.draft
      const endDate = shift(d.startDate,Number(e.currentTarget.dataset.days))
      this.setData({draft:{...d,endDate,endTime:d.startTime},active:'start'})
      this.render(endDate.slice(0,7))
    },
    setClock(e) {
      const {active,draft,hour,minute} = this.data
      const {unit,value} = e.currentTarget.dataset
      const v = pad(value)
      const time = unit==='hour' ? v+':'+minute : hour+':'+v
      this.setData({draft:{...draft,[active+'Time']:time}})
      this.render()
    },
    done() {
      if (this.data.clock) {
        this.setData({clock:false})
        return
      }
      const {draft,mode,locked} = this.data
      const {when,message} = validate(draft,mode==='rental',locked,new Date(),this.data.zone)
      if (message) return this.setData({message})
      this.triggerEvent('confirm',{...draft,when})
    }
  }
})
