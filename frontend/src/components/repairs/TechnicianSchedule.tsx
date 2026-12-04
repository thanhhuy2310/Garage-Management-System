import { useState, useEffect } from 'react'
import { garageApi } from '../../api/garage'
import { errorMessage } from '../../api/client'
import { useGarageQuery } from '../../hooks/useGarageQuery'
import type { TechnicianWorkload } from '../../types/garage'
import { Button, Input, Select } from '../ui'
import { QueryState } from '../garage/QueryState'

export default function TechnicianSchedule({technicians,onSaved,onBusyChange}:{technicians:TechnicianWorkload[];onSaved:()=>void;onBusyChange:(busy:boolean)=>void}) {
  const shifts=useGarageQuery(garageApi.technicianShifts)
  const [id,setId]=useState('')
  const [date,setDate]=useState(()=>new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Ho_Chi_Minh'}).format(new Date()))
  const [selected,setSelected]=useState<number[]>([])
  const [limit,setLimit]=useState(2)
  const [busy,setBusy]=useState(false)
  const [message,setMessage]=useState('')
  const [loadingSchedule,setLoadingSchedule]=useState(false)
  const [scheduleError,setScheduleError]=useState(false)
  useEffect(()=>{
    if(!id||!date)return
    const controller=new AbortController()
    setLoadingSchedule(true);setScheduleError(false)
    garageApi.technicianSchedule(date,controller.signal).then(rows=>{
      if(controller.signal.aborted)return
      const current=rows.find(t=>t.id===Number(id))
      setSelected(current?.shifts.map(s=>s.id)??[]);setLimit(current?.vehicleLimit??2)
    }).catch(e=>{if(!controller.signal.aborted){setMessage(errorMessage(e));setScheduleError(true)}})
      .finally(()=>{if(!controller.signal.aborted)setLoadingSchedule(false)})
    return ()=>controller.abort()
  },[id,date])
  async function save(action:()=>Promise<unknown>) {
    setBusy(true); onBusyChange(true); setMessage('')
    try { await action(); setMessage('Đã lưu thành công.'); shifts.reload(); onSaved() }
    catch(e) { setMessage(errorMessage(e,'Không lưu được lịch làm việc.')) }
    finally {setBusy(false);onBusyChange(false)}
  }
  function toggleShift(shiftId:number, checked:boolean) {
    setSelected(current=>checked
      ? current.length < 2 ? [...current,shiftId] : current
      : current.filter(value=>value!==shiftId))
  }
  return <details className="rounded-xl border border-border bg-surface p-4 shadow-sm"><summary className="min-h-11 cursor-pointer py-2 font-semibold">Phân công ca làm và lịch nghỉ</summary>
    <QueryState loading={shifts.loading} error={shifts.error} onRetry={shifts.reload}/>
    <fieldset disabled={busy} className="mt-3 space-y-3">
      <Select label="Kỹ thuật viên cần xếp lịch" value={id} onChange={e=>{setId(e.target.value);const t=technicians.find(t=>t.id===Number(e.target.value));setLimit(t?.vehicleLimit??2);setSelected(t?.shifts.map(s=>s.id)??[])}} options={[{value:'',label:'Chọn kỹ thuật viên'},...technicians.map(t=>({value:String(t.id),label:t.fullName}))]}/>
      <Input label="Ngày làm việc" type="date" value={date} onChange={e=>{setDate(e.target.value);setSelected([])}}/>
      <Input label="Giới hạn xe đồng thời" type="number" min={1} max={100} value={limit} onChange={e=>setLimit(Number(e.target.value))}/>
      <div className="space-y-2" aria-label="Hai ca làm việc hiện hành">
        <div><h3 className="font-medium">Ca làm trong ngày</h3><p className="text-sm text-muted-foreground">Có thể chọn cả hai ca. Bỏ chọn toàn bộ để ghi nhận ngày nghỉ.</p></div>
        {shifts.data?.map(s=><label key={s.id} className="flex min-h-14 cursor-pointer items-center gap-3 rounded-lg border border-border px-3 py-2 hover:bg-muted/40">
          <input type="checkbox" className="size-5 accent-primary" checked={selected.includes(s.id)} disabled={!selected.includes(s.id)&&selected.length>=2} onChange={e=>toggleShift(s.id,e.target.checked)}/>
          <span className="min-w-0 flex-1"><span className="block font-medium">{s.name}</span><span className="block text-sm text-muted-foreground">{s.start.slice(0,5)} – {s.end.slice(0,5)}</span></span>
          {selected.includes(s.id)&&<span className="rounded-full bg-primary/10 px-2.5 py-1 text-xs font-medium text-primary">Đã xếp</span>}
        </label>)}
      </div>
      <Button type="button" disabled={loadingSchedule||scheduleError||!id||!date||!Number.isInteger(limit)||limit<1||limit>100||!!shifts.error||shifts.loading} onClick={()=>save(()=>garageApi.saveTechnicianSchedule(Number(id),{date,shiftIds:selected,vehicleLimit:limit}))}>{loadingSchedule?'Đang tải lịch…':'Lưu lịch ngày đã chọn'}</Button>
    </fieldset><p role="status" aria-live="polite" className="mt-2 text-sm">{message}</p>
  </details>
}
