#!/usr/bin/env python3
"""Create fictional records for a private garage presentation environment.
Run explicitly; never invoked by the app or deployment. Python 3.9+, standard library only.
"""
import argparse
import getpass
import json
import secrets
import sys
import uuid
from datetime import datetime, timedelta, timezone
from urllib.parse import urlsplit
from urllib.request import Request, build_opener, HTTPRedirectHandler
from urllib.error import HTTPError, URLError

VN = timezone(timedelta(hours=7))

class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

OPENER = build_opener(NoRedirect())

def pdf_sample(title, body):
    # Deliberately marked fictional; minimal valid ASCII PDF, no external dependency.
    def esc(s):
        return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
    lines = ["SAMPLE ONLY - NOT AN INSURANCE DOCUMENT", title, body,
             "For academic presentation only. No legal or financial validity."]
    stream = ("BT /F1 12 Tf 45 780 Td " + " 0 -23 Td ".join(
        "(" + esc(line) + ") Tj" for line in lines) + " ET").encode("ascii")
    objs = [b"<< /Type /Catalog /Pages 2 0 R >>",
            b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
            b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            b"<< /Length " + str(len(stream)).encode() + b" >>\nstream\n" + stream + b"\nendstream"]
    out = b"%PDF-1.4\n"
    offsets = [0]
    for i, obj in enumerate(objs, 1):
        offsets.append(len(out))
        out += str(i).encode() + b" 0 obj\n" + obj + b"\nendobj\n"
    xref = len(out)
    out += ("xref\n0 6\n0000000000 65535 f \n" +
            "".join("%010d 00000 n \n" % x for x in offsets[1:]) +
            "trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n" % xref).encode()
    return out

class Api:
    def __init__(self, base):
        self.base = base
    def call(self, method, path, token=None, payload=None, multipart=None):
        headers = {"Accept": "application/json"}
        if token:
            headers["Authorization"] = "Bearer " + token
        data = None
        if multipart:
            fields, filename, content = multipart
            boundary = "garage-" + uuid.uuid4().hex
            chunks = []
            for key, val in fields.items():
                chunks.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" +
                               key + "\"\r\n\r\n" + str(val) + "\r\n").encode())
            chunks.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" +
                           filename + "\"\r\nContent-Type: application/pdf\r\n\r\n").encode() + content + b"\r\n")
            chunks.append(("--" + boundary + "--\r\n").encode())
            data = b"".join(chunks)
            headers["Content-Type"] = "multipart/form-data; boundary=" + boundary
        elif payload is not None:
            data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
            headers["Content-Type"] = "application/json"
        try:
            with OPENER.open(Request(self.base + path, data=data, headers=headers, method=method), timeout=90) as r:
                body = json.loads(r.read().decode("utf-8"))
        except HTTPError as e:
            try:
                msg = json.loads(e.read().decode("utf-8")).get("message", "")
            except Exception:
                msg = ""
            raise RuntimeError("%s %s: HTTP %s %s" % (method, path, e.code, msg)) from None
        if body.get("success") is False or "data" not in body:
            raise RuntimeError("%s %s: %s" % (method, path, body.get("message", "Invalid API response")))
        return body["data"]
    def login(self, username, password, role):
        result = self.call("POST", "/api/auth/login", payload={"username": username, "password": password})
        if result["account"]["role"] != role or not result.get("accessToken"):
            raise RuntimeError("Expected role " + role + " with Bearer token")
        return result["accessToken"]

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--url", default="http://localhost:8080")
    p.add_argument("--allow-remote-demo", action="store_true", help="Permit HTTPS target ONLY if it is an isolated demo environment")
    p.add_argument("--simulated-payments", action="store_true", help="Also record fictional payments and close one insurance case; demo DB only")
    a = p.parse_args()
    base = a.url.rstrip("/")
    u = urlsplit(base)
    local = u.hostname in ("localhost", "127.0.0.1", "::1")
    if u.username or u.password or u.query or u.fragment or u.path or not u.hostname:
        p.error("Use a base URL without credentials, path or query.")
    if not ((local and u.scheme in ("http", "https")) or (a.allow_remote_demo and u.scheme == "https")):
        p.error("Remote targets require HTTPS and --allow-remote-demo.")
    print("Target:", base)
    print("This ADDS fictional customers, accounts, orders and stock. Existing records are not reset.")
    print("Only use an isolated presentation database. Each run creates a new batch; do not retry blindly.")
    if a.simulated_payments:
        print("WARNING: simulated payments will affect demo revenue and receivables.")
    if input("Type SEED DEMO to confirm this is a dedicated demo environment: ") != "SEED DEMO":
        return
    api = Api(base)
    manager_name = input("Existing MANAGER username: ").strip()
    manager = api.login(manager_name, getpass.getpass("Manager password: "), "MANAGER")
    admin_name = input("Existing ADMIN username: ").strip()
    admin = api.login(admin_name, getpass.getpass("Admin password: "), "ADMIN")
    password = getpass.getpass("New sample-account password (8-72 characters): ")
    if not 8 <= len(password) <= 72 or len(password.encode("utf-8")) > 72:
        raise ValueError("Invalid password length")
    def call(method, path, payload=None, token=manager):
        return api.call(method, path, token, payload)
    def post(path, payload=None, token=manager):
        return call("POST", path, payload, token)
    def get(path, token=manager):
        return call("GET", path, token=token)
    def put(path, payload, token=manager):
        return call("PUT", path, payload, token)
    warehouses = get("/api/spare-parts/warehouses")
    if not warehouses:
        raise RuntimeError("Create a warehouse in the demo database first; no data has been seeded.")
    warehouse = warehouses[0]["id"]
    # Use existing non-overlapping shifts; do not modify global shift definitions.
    shifts = get("/api/technicians/shifts")
    shifts = sorted(shifts, key=lambda x: x["start"])
    selected = []
    for shift in shifts:
        if not selected or shift["start"] >= selected[-1]["end"]:
            selected.append(shift)
    if not selected:
        raise RuntimeError("No existing shifts. Add ordinary work shifts in Manager first.")
    tag = uuid.uuid4().hex[:7]
    today = datetime.now(VN).date()
    owner = "Nguyễn Minh Hạnh"
    username = "minhhanh_" + tag
    print("Batch:", tag, "| Customer username:", username, flush=True)
    reg = api.call("POST", "/api/auth/register", payload={
        "fullName": owner, "username": username, "password": password,
        "phone": "09" + str(secrets.randbelow(100000000)).zfill(8),
        "email": username + "@example.invalid", "address": "Tân Phú, TP. Hồ Chí Minh"})
    customer_id = reg["account"]["customerId"]
    customer = api.login(username, password, "CUSTOMER")
    def employee(name, prefix, position, role):
        emp = post("/api/employees", {"fullName": name, "position": position, "technician": role == "TECHNICIAN"})
        user = prefix + "_" + tag
        post("/api/accounts", {"employeeId": emp["id"], "username": user, "password": password, "role": role}, admin)
        token = api.login(user, password, role)
        print(role, user, "ID", emp["id"], flush=True)
        return emp["id"], token
    tech, mechanic = employee("Trần Quốc Bình", "quocbinh", "Kỹ thuật viên", "TECHNICIAN")
    free, _ = employee("Phạm Minh Đức", "minhduc", "Kỹ thuật viên", "TECHNICIAN")
    off, _ = employee("Lê Hoàng Nam", "hoangnam", "Kỹ thuật viên", "TECHNICIAN")
    _, advisor = employee("Lê Thanh Hà", "thanhha", "Cố vấn dịch vụ", "RECEPTIONIST")
    _, store = employee("Võ Ngọc Lan", "ngoclan", "Nhân viên kho", "WAREHOUSE")
    for employee_id, ids in ((tech, [s["id"] for s in selected]), (free, [s["id"] for s in selected]), (off, [])):
        for day in (today, today + timedelta(days=1)):
            put("/api/technicians/%s/schedule" % employee_id,
                {"date": str(day), "shiftIds": ids, "vehicleLimit": 2})
    def catalog(name, kind, price):
        # Reuse exact active name/price/type if it exists; never change existing catalog rows.
        for s in get("/api/services"):
            if s["name"] == name and s.get("type") == kind and s["unitPrice"] == price and s.get("active", True):
                return s["id"]
        return post("/api/services", {"name": name, "type": kind, "unitPrice": price,
                                     "description": "Dịch vụ tại xưởng", "active": True})["id"]
    maintenance = catalog("Bảo dưỡng phanh định kỳ", "Bảo dưỡng", 250000)
    inspection = catalog("Kiểm tra hệ thống điện", "Kiểm tra", 150000)
    repair_service = catalog("Sửa chữa và sơn cản sau", "Sửa chữa", 2000000)
    oil = post("/api/spare-parts", {"warehouseId": warehouse, "name": "Lọc dầu động cơ " + tag.upper(),
                                    "manufacturer": "Denso", "unitPrice": 150000, "minStockLevel": 3})["id"]
    lamp = post("/api/spare-parts", {"warehouseId": warehouse, "name": "Cụm đèn hậu phải " + tag.upper(),
                                     "manufacturer": "Koito", "unitPrice": 1200000, "minStockLevel": 2})["id"]
    post("/api/warehouse/imports", {"supplier": "Nhà cung cấp Phụ tùng An Phát (hồ sơ mẫu)",
         "note": "Bộ dữ liệu trình bày " + tag, "items": [
             {"partId": oil, "quantity": 20, "unitPrice": 100000},
             {"partId": lamp, "quantity": 8, "unitPrice": 900000}]}, store)
    vehicles = []
    for brand, model, year, mileage in (("Toyota", "Vios", 2021, 42000), ("Honda", "City", 2022, 28000),
                                       ("Hyundai", "Accent", 2023, 19000), ("Mazda", "CX-5", 2020, 65000),
                                       ("Kia", "Seltos", 2022, 31000)):
        plate = "51K-" + str(secrets.randbelow(100000)).zfill(5)
        v = post("/api/vehicles", {"customerId": customer_id, "licensePlate": plate, "brand": brand,
                                   "model": model, "year": year, "mileage": mileage}, customer)
        vehicles.append(v)
        print("Vehicle:", plate, brand, model, "ID", v["id"], flush=True)
    def booking(v, day, service):
        slots = get("/api/appointments/availability?date=" + str(day), customer)["slots"]
        slot = next((s for s in slots if s["remaining"] > 0), None)
        if not slot:
            raise RuntimeError("No available appointment on " + str(day))
        return post("/api/appointments", {"vehicleId": v["id"], "serviceId": service,
                    "date": str(day), "time": slot["time"]}, customer)
    booking(vehicles[0], today + timedelta(days=1), maintenance)
    def receive(v, condition, request):
        return post("/api/receptions", {"customerId": customer_id, "vehicleId": v["id"],
                    "initialCondition": condition, "customerRequest": request}, advisor)["id"]
    def order(reception, service):
        return post("/api/repair-orders", {"receptionId": reception,
                    "services": [{"serviceId": service, "quantity": 1}]}, advisor)["order"]["id"]
    def quote(order_id, service, part=None, count=1, approve=False):
        lines = [{"kind": "SERVICE", "itemId": service, "quantity": 1}]
        if part:
            lines.append({"kind": "PART", "itemId": part, "quantity": count})
        q = post("/api/quotations", {"repairOrderId": order_id, "lines": lines}, advisor)
        path = "/api/quotations/" + str(q["id"])
        sent = post(path + "/send", {"version": q["version"]}, advisor)
        if approve:
            post(path + "/decision", {"version": sent["version"], "accepted": True}, customer)
        return q
    # One quotation is left for the presenter/customer to approve.
    r = receive(vehicles[1], "Đèn cảnh báo điện sáng, xe vẫn vận hành được", "Kiểm tra hệ thống điện")
    o = order(r, inspection)
    quote(o, inspection)
    # One insurance case is ready for a manual assessment/decision demo.
    v = vehicles[2]
    r = receive(v, "Cản sau móp và đèn hậu phải nứt", "Sửa chữa theo bảo hiểm vật chất xe")
    o = order(r, repair_service)
    q = quote(o, repair_service, lamp, approve=True)
    company = post("/api/insurance/companies", {"code": "MV-" + tag.upper(),
        "name": "Bảo hiểm Minh Việt", "email": "minhviet@example.invalid",
        "address": "TP. Hồ Chí Minh", "assessorName": "Nguyễn Hoàng Nam",
        "assessorContact": "giamdinh@example.invalid", "active": True})["id"]
    policy = post("/api/insurance/policies", {"companyId": company, "vehicleId": v["id"],
        "policyholderCustomerId": customer_id, "policyNumber": "MV/VCX/" + tag.upper(),
        "insuranceType": "VAT_CHAT_XE", "startDate": str(today - timedelta(days=90)),
        "endDate": str(today + timedelta(days=275)), "registeredOwnerName": owner,
        "certificateOwnerName": owner, "insuredAmount": 650000000, "deductible": 500000,
        "certificateReference": "GCN-" + tag.upper(), "repairShopTerms": "Gara được chấp thuận",
        "partsTerms": "Theo kết quả giám định"}, advisor)["id"]
    post("/api/insurance/policies/%s/verification" % policy,
         {"status": "DA_XAC_MINH", "note": "Đối chiếu thông tin trong hồ sơ giả lập"}, advisor)
    claim = post("/api/insurance/claims", {"policyId": policy, "receptionId": r,
        "insurerClaimNumber": "MV-HS-" + tag.upper(),
        "incidentAt": str(today - timedelta(days=1)) + "T09:30:00",
        "incidentLocation": "Bãi đỗ xe giả lập tại Tân Phú",
        "causeDescription": "Va chạm nhẹ với cột bê tông khi lùi xe",
        "damageDescription": "Móp cản sau, nứt đèn hậu phải"}, advisor)["id"]
    cp = "/api/insurance/claims/" + str(claim)
    def version():
        return get(cp + "/casework", advisor)["version"]
    for status in ("DA_THONG_BAO", "CHO_GIAM_DINH"):
        put(cp + "/follow-up", {"version": version(), "status": status,
             "assessor": "Nguyễn Hoàng Nam", "note": "Theo dõi hồ sơ giả lập"}, advisor)
    def upload(category, title, desc):
        existing = {d["id"] for d in get(cp + "/casework", advisor)["documents"]}
        api.call("POST", cp + "/documents", advisor, multipart=(
            {"version": version(), "category": category}, category.lower() + ".pdf", pdf_sample(title, desc)))
        docs = get(cp + "/casework", advisor)["documents"]
        added = [d["id"] for d in docs if d["id"] not in existing]
        if len(added) != 1:
            raise RuntimeError("Cannot identify the uploaded sample document")
        return added[0]
    assessment = upload("GIAM_DINH", "Inspection record " + tag, "Rear bumper and right tail lamp.")
    post(cp + "/assessments", {"version": version(), "documentId": assessment,
         "damage": "Cản sau, cụm đèn hậu phải", "finding": "Sửa và sơn cản sau; thay đèn hậu phải"}, advisor)
    evidence = upload("QUYET_DINH", "Sample approval " + tag, "Approved VND 2700000; customer VND 500000.")
    allocation = [{"lineId": l["id"], "amount": 1500000 if l["kind"] == "SERVICE" else 1200000}
                  for l in q["lines"]]
    post(cp + "/finance/manual-decision", {"allocation": {"version": version(), "quoteId": q["id"],
         "revision": q["revision"], "direct": True, "lines": allocation}, "documentId": evidence,
         "reference": "MV/QD/" + tag.upper(), "reason": "Giả lập mức miễn thường 500.000 đồng"}, advisor)
    print("Insurance case prepared:", claim, "| quote 3,200,000 VND; approved 2,700,000 VND", flush=True)
    # Ordinary repair and optional financial examples require a technician in a real current shift.
    r2 = receive(vehicles[3], "Phanh có tiếng kêu nhẹ", "Bảo dưỡng phanh và thay lọc dầu")
    o2 = order(r2, maintenance)
    q2 = quote(o2, maintenance, oil, count=2, approve=True)
    # A separate received vehicle for demonstration of creating a new repair order.
    receive(vehicles[4], "Xe đến kiểm tra định kỳ", "Kiểm tra tổng quát")
    post("/api/maintenance-reminders", {"vehicleId": vehicles[0]["id"], "serviceId": maintenance,
         "dueDate": str(today + timedelta(days=30)), "dueKm": 47000,
         "note": "Nhắc bảo dưỡng theo ngày hoặc số km"}, advisor)
    post("/api/maintenance-reminders", {"vehicleId": vehicles[3]["id"], "serviceId": maintenance,
         "dueDate": str(today), "note": "Lịch đến hạn để trình bày cơ chế nhắc"}, advisor)
    def progress(path, before, after):
        put(path + "/progress", {"expectedStatus": before, "status": after, "notes": "Ghi nhận tại xưởng mẫu"}, mechanic)
    def finish(order_id, service, part, issued, used):
        op = "/api/repair-orders/" + str(order_id)
        post(op + "/technicians", {"technicianId": tech, "notes": "Thực hiện theo báo giá"})
        progress(op, "MOI_TAO", "DANG_KIEM_TRA")
        progress(op, "DANG_KIEM_TRA", "DANG_SUA")
        sp = op + "/services/" + str(service)
        progress(sp, "CHO_SUA", "DANG_SUA")
        issue = post("/api/warehouse/exports", {"repairOrderId": order_id, "requestedTechnicianId": tech,
                     "reason": "Cấp phụ tùng theo báo giá", "items": [{"partId": part, "quantity": issued}]})["id"]
        ip = "/api/warehouse/exports/" + str(issue)
        post(ip + "/confirm-issue", token=store)
        post(ip + "/items/%s/confirm" % part, {"actualUsed": used}, mechanic)
        if issued > used:
            post(ip + "/items/%s/confirm-return" % part, token=store)
        progress(sp, "DANG_SUA", "HOAN_TAT")
        progress(op, "DANG_SUA", "HOAN_TAT")
        return post("/api/invoices", {"repairOrderId": order_id}, advisor)["invoice"]
    def payment(invoice_id, amount, **extra):
        post("/api/invoices/%s/payments" % invoice_id, dict(amount=amount, method="TIEN_MAT",
             requestId=str(uuid.uuid4()), **extra), advisor)
    current = next((x for x in get("/api/technicians/workload") if x["id"] == tech), {})
    if current.get("assignable"):
        bill = finish(o2, maintenance, oil, 2, 1)
        print("Normal invoice:", bill["id"], "total", bill["total"], flush=True)
        if a.simulated_payments:
            payment(bill["id"], bill["total"])
        insured_bill = finish(o, repair_service, lamp, 1, 1)
        finance = get(cp + "/finance", advisor)
        post(cp + "/finance/settlements", {"version": version(), "invoiceId": insured_bill["id"],
             "proposalId": finance["proposals"][0]["id"], "lines": allocation}, advisor)
        if a.simulated_payments:
            payment(insured_bill["id"], 500000)
            bank = upload("CHUYEN_TIEN", "Sample transfer " + tag, "Simulated insurer receipt VND 2700000.")
            post("/api/invoices/%s/payments" % insured_bill["id"], {"amount": 2700000,
                 "method": "CHUYEN_KHOAN", "payer": "INSURER", "documentId": bank,
                 "reference": "MV-BANK-" + tag, "requestId": str(uuid.uuid4())}, advisor)
            post(cp + "/finance/close?version=" + str(version()), token=advisor)
        print("Insurance invoice:", insured_bill["id"], flush=True)
    else:
        print("Outside assigned shift: both approved orders remain ready for assignment; no rules bypassed.")
    check = post("/api/warehouse/checks", {"partIds": [oil], "note": "Kiểm kê phụ tùng " + tag}, store)
    qty = get("/api/spare-parts/" + str(oil), store)["stockQuantity"]
    put("/api/warehouse/checks/%s/items/%s" % (check["id"], oil),
        {"actualQuantity": qty, "reason": "Đối chiếu số lượng thực tế"}, store)
    print("Inventory check prepared:", check["id"])
    print("DONE. Login customer:", username, "| staff usernames printed above.")
    print("Password: the one you entered. Do not share these credentials publicly.")

if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, ValueError, URLError, KeyError, StopIteration) as e:
        print("Stopped:", e, file=sys.stderr)
        print("Earlier successful API writes remain. Check the batch/IDs before rerunning; no rollback or reset.", file=sys.stderr)
        sys.exit(1)
