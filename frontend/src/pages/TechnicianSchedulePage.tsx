import { garageApi } from "../api/garage"
import { useGarageQuery } from "../hooks/useGarageQuery"
import { QueryState } from "../components/garage/QueryState"
import { Button } from "../components/ui"
import TechnicianSchedule from "../components/repairs/TechnicianSchedule"

export default function TechnicianSchedulePage() {
  const query = useGarageQuery(garageApi.technicianWorkload)
  return (
    <div className="mx-auto max-w-5xl space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-xl font-bold">Lịch làm việc kỹ thuật viên</h2>
          <p className="mt-1 text-sm text-muted-foreground">
            Xếp ca theo ngày, đăng ký ngày nghỉ và cấu hình giới hạn xe cho từng kỹ thuật viên.
          </p>
        </div>
        <Button variant="outline" disabled={query.loading} onClick={query.reload}>Làm mới danh sách</Button>
      </div>
      <QueryState loading={query.loading} error={query.error} onRetry={query.reload} />
      <TechnicianSchedule technicians={query.data ?? []} onSaved={query.reload} />
    </div>
  )
}
