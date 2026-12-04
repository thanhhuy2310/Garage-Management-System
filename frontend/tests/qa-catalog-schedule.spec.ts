import { expect, test, type Page } from "@playwright/test"

const service = { id: 11, name: "Bảo dưỡng định kỳ", type: "BAO_DUONG", active: true, unitPrice: 250000, description: "Kiểm tra xe" }
const shift = { id: 1, name: "Ca sáng", start: "08:00:00", end: "12:00:00" }
const workload = [
  { id: 7, fullName: "KTV kiểm thử", activeVehicles: 0, pendingTasks: 0, completedToday: 0, vehicleLimit: 2, status: "Còn trống", shiftStatus: "Trong ca", assignable: true, shifts: [shift] },
  { id: 8, fullName: "KTV ngoài ca", activeVehicles: 0, pendingTasks: 0, completedToday: 0, vehicleLimit: 2, status: "Còn trống", shiftStatus: "Ngoài ca", assignable: false, shifts: [shift] },
]
async function setup(page: Page, role = "MANAGER") {
  const account = { id: 1, username: "qa-user", role, active: true, customerId: null, employeeId: 7 }
  await page.context().addCookies([{ name: "garage_session", value: "qa-fixture", url: "http://127.0.0.1:5177", httpOnly: true, sameSite: "Strict" }])
  await page.addInitScript(a => {
    if (!sessionStorage.getItem("qa_session_initialized")) {
      localStorage.setItem("garage_account", JSON.stringify(a))
      sessionStorage.setItem("qa_session_initialized", "1")
    }
  }, account)
  let active = true
  let deletes = 0
  let serviceError = 0
  const requests: string[] = []
  await page.route(url => url.pathname.startsWith("/api/"), async route => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    const method = request.method()
    requests.push(path)
    const reply = (data: unknown, status = 200, message = "OK") => route.fulfill({ status, json: { success: status < 400, data, message } })
    if (path === "/api/auth/me") return reply(account)
    if (path === "/api/services" && method === "GET") {
      if (serviceError) return reply(null, serviceError, `Lỗi kiểm thử ${serviceError}. Vui lòng thử lại.`)
      // Deliberately return the inactive record too; UI must defend against stale lists.
      return reply([{ ...service, active }, { ...service, id: 12, name: "Kiểm tra phanh", type: "KIEM_TRA" }, { ...service, id: 13, name: "Sửa phanh", type: "SUA_CHUA" }])
    }
    if (path === "/api/services/11" && method === "DELETE") {
      deletes++
      active = false
      return reply({ ...service, active })
    }
    if (path === "/api/technicians/workload") return reply(workload)
    if (path === "/api/technicians/shifts") return reply([shift])
    if (path === "/api/technicians/me/schedule") return reply([shift])
    if (path === "/api/technicians/shifts/1" && method === "PUT") return reply(null,409,"Giờ ca mới trùng với ca đã xếp cho kỹ thuật viên. Vui lòng điều chỉnh lịch trước.")
    if (path === "/api/technicians/me/repair-orders") return reply([])
    if (path === "/api/repair-orders/42/approved-parts") return reply([])
    const order = {id:42,receptionId:18,licensePlate:"51A-12345",brand:"Toyota",model:"Vios",customerName:"Khách kiểm thử",createdAt:"2026-12-01T08:00:00",startedAt:null,completedAt:null,status:"MOI_TAO",result:null,customerRequest:"Kiểm tra phanh",initialCondition:"Phanh kêu"}
    if (path === "/api/repair-orders/42") return reply({order,services:[],assignments:[],progress:[]})
    if (path === "/api/repair-orders/42/technicians") return reply([])
    if (path === "/api/repair-orders") return reply([order])
    return reply(null, 404, "Unexpected test API request")
  })
  return { requests, deletes: () => deletes, failServices: (status: number) => { serviceError = status } }
}

test("catalog uses Vietnamese groups, aligned controls and hides inactive services after reload", async ({ page }) => {
  const state = await setup(page)
  const errors: string[] = []
  page.on("pageerror", e => errors.push(e.message))
  const listRequest = page.waitForRequest(r => new URL(r.url()).pathname === "/api/services" && r.method() === "GET")
  await page.goto("/admin/services")
  expect(new URL((await listRequest).url()).searchParams.get("includeInactive")).not.toBe("true")
  const heading = page.getByRole("heading", { name: service.name, exact: true })
  await expect(heading).toBeVisible()
  const card = heading.locator("..")
  await expect(card.getByText("Bảo dưỡng", { exact: true })).toBeVisible()
  await expect(page.getByLabel("Nhóm dịch vụ")).toContainText("Kiểm tra")
  await expect(page.getByLabel("Nhóm dịch vụ")).toContainText("Sửa chữa")
  await expect(page.getByLabel("Nhóm dịch vụ")).not.toContainText("BAO_DUONG")
  const edit = card.getByRole("button", { name: `Sửa ${service.name}` })
  const remove = card.getByRole("button", { name: "Ngừng cung cấp", exact: true })
  await expect(edit).toBeVisible()
  await expect(remove).toBeVisible()
  const a = await edit.boundingBox()
  const b = await remove.boundingBox()
  expect(a).not.toBeNull()
  expect(b).not.toBeNull()
  expect(Math.abs(a!.y-b!.y)).toBeLessThanOrEqual(2)
  expect(Math.abs(a!.height-b!.height)).toBeLessThanOrEqual(2)
  expect(await page.locator("#admin-content").evaluate(e => e.scrollWidth <= e.clientWidth)).toBe(true)
  await remove.click()
  await page.getByRole("dialog").getByRole("button", {name:"Xác nhận",exact:true}).click()
  await expect(page.getByText("Đã ngừng cung cấp dịch vụ. Lịch sử được giữ nguyên.", {exact:true})).toBeVisible()
  await expect(heading).toHaveCount(0)
  await page.reload()
  await expect(page.getByRole("heading",{name:"Kiểm tra phanh",exact:true})).toBeVisible()
  await expect(heading).toHaveCount(0)
  expect(state.deletes()).toBe(1)
  expect(errors).toEqual([])
})

test("manager schedule is a dedicated page and rejected shift edits show the API conflict", async ({ page }) => {
  await setup(page)
  await page.goto("/admin/technician-schedule")
  await expect(page.getByRole("heading",{name:"Xếp lịch làm việc và lịch nghỉ"})).toBeVisible()
  await expect(page.getByText("Ca sáng (08:00–12:00)",{exact:true})).toBeVisible()
  await page.getByLabel("Ca làm",{exact:true}).selectOption("1")
  await page.getByRole("button",{name:"Lưu ca làm",exact:true}).click()
  await expect(page.getByText("Giờ ca mới trùng với ca đã xếp cho kỹ thuật viên. Vui lòng điều chỉnh lịch trước.",{exact:true})).toBeVisible()
})

test("technician uses only personal schedule and cannot open manager schedule",async ({page})=>{
  const state=await setup(page,"TECHNICIAN")
  await page.goto("/admin/my-schedule")
  await expect(page.getByRole("heading",{name:"Lịch làm việc của tôi",exact:true,level:2})).toBeVisible()
  await expect(page.getByRole("heading",{name:"Ca sáng",exact:true})).toBeVisible()
  await expect(page.getByRole("button",{name:"Lịch làm việc KTV",exact:true})).toHaveCount(0)
  await page.goto("/admin/technician-schedule")
  await expect(page).toHaveURL(/\/admin\/technician$/)
  expect(state.requests).not.toContain("/api/technicians/workload")
  expect(state.requests).not.toContain("/api/technicians/shifts")
})


test("assignment lists outside-shift technicians without offering them as selectable", async ({page}) => {
  await setup(page)
  await page.goto("/admin/repair")
  await page.getByRole("button",{name:/Xem phiếu #42/}).click()
  await page.getByRole("button",{name:"Phân công KTV",exact:true}).click()
  const dialog=page.getByRole("dialog")
  const unavailable=dialog.getByRole("row").filter({hasText:"KTV ngoài ca"})
  await expect(unavailable).toBeVisible()
  await expect(unavailable.getByText("Không thể nhận",{exact:true})).toBeVisible()
  await expect(unavailable.getByText("Đang rảnh",{exact:true})).toHaveCount(0)
  await expect(dialog.getByLabel("Kỹ thuật viên",{exact:true}).locator('option[value="8"]')).toHaveCount(0)
  await expect(dialog.getByLabel("Kỹ thuật viên",{exact:true}).locator('option[value="7"]')).toHaveCount(1)
  await expect(dialog.getByText("Xếp lịch làm việc và lịch nghỉ",{exact:true})).toHaveCount(0)
})

for (const status of [400,403,404,409,500]) {
  test(`service list handles HTTP ${status} and can retry`,async ({page})=>{
    const state=await setup(page)
    state.failServices(status)
    await page.goto("/admin/services")
    await expect(page.locator("#admin-content").getByRole("alert")).toHaveText(`Lỗi kiểm thử ${status}. Vui lòng thử lại.`)
    state.failServices(0)
    await page.getByRole("button",{name:"Thử lại",exact:true}).click()
    await expect(page.getByRole("heading",{name:service.name,exact:true})).toBeVisible()
  })
}

test("HTTP 401 clears remembered account and redirects to login", async ({page})=>{
  const state=await setup(page)
  state.failServices(401)
  await page.goto("/admin/services")
  await expect(page).toHaveURL(/\/login$/)
  expect(await page.evaluate(()=>localStorage.getItem("garage_account"))).toBeNull()
  await expect(page.getByRole("heading",{name:service.name,exact:true})).toHaveCount(0)
})
