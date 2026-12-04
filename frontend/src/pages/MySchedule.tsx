import { useCallback, useState } from "react"
import { api, unwrap } from "../api/client"
import type { ApiResponse } from "../api/types"
import type { TechnicianShift } from "../types/garage"
import { useGarageQuery } from "../hooks/useGarageQuery"
import { QueryState } from "../components/garage/QueryState"
import { Button, Card } from "../components/ui"
import { navigateTo } from "../router"

export default function MySchedule() {
  const today = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(new Date())
  const [date, setDate] = useState(today)
  const fetchSchedule = useCallback(async (signal: AbortSignal) => unwrap(await api.get<ApiResponse<TechnicianShift[]>>("/api/technicians/me/schedule", { signal, params: { date } })), [date])
  const query = useGarageQuery(fetchSchedule)
  return <div className="mx-auto max-w-4xl space-y-5">
    <h2 className="text-xl font-bold">Lịch làm việc của tôi</h2>
    <p className="text-sm text-muted-foreground">Ca làm việc do quản lý phân công. Công việc sửa chữa được hiển thị riêng.</p>
    <div className="flex flex-wrap items-end gap-3">
      <label>Ngày làm việc<input className="block rounded border border-border p-2" type="date" value={date} onChange={e => { if (e.target.value) setDate(e.target.value) }} /></label>
      <Button variant="outline" onClick={() => setDate(today)}>Hôm nay</Button>
      <Button disabled={query.loading} onClick={query.reload}>Tải lại</Button>
      <Button variant="outline" onClick={() => navigateTo("/admin/technician")}>Công việc được phân công</Button>
    </div>
    {date === today && <p className="text-primary">Lịch hôm nay</p>}
    <QueryState loading={query.loading} error={query.error} onRetry={query.reload} />
    {!query.loading && !query.error && (query.data?.length ? query.data.map(shift => <Card key={shift.id} className="p-5">
      <h3 className="font-semibold">{shift.name}</h3>
      <p>{shift.start.slice(0, 5)} – {shift.end.slice(0, 5)}</p>
      <p className="text-sm text-muted-foreground">Đã phân công</p>
    </Card>) : <Card className="p-6">Bạn chưa được phân ca trong ngày này.</Card>)}
  </div>
}
