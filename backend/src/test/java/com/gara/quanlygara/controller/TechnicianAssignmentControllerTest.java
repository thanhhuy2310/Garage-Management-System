package com.gara.quanlygara.controller;

import com.gara.quanlygara.entity.Account;
import com.gara.quanlygara.entity.AccountRole;
import com.gara.quanlygara.entity.Employee;
import com.gara.quanlygara.entity.RepairOrder;
import com.gara.quanlygara.entity.Technician;
import com.gara.quanlygara.entity.TechnicianAssignment;
import com.gara.quanlygara.entity.TechnicianAssignmentId;
import com.gara.quanlygara.repository.AccountRepository;
import com.gara.quanlygara.repository.EmployeeRepository;
import com.gara.quanlygara.repository.RepairOrderRepository;
import com.gara.quanlygara.repository.TechnicianAssignmentRepository;
import com.gara.quanlygara.repository.TechnicianRepository;
import com.gara.quanlygara.security.JwtService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDateTime;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TechnicianAssignmentControllerTest.FixedBusinessTime.class)
class TechnicianAssignmentControllerTest extends ApiTestSupport {

    @TestConfiguration
    static class FixedBusinessTime {
        @Bean @Primary
        Clock testBusinessClock() {
            return Clock.fixed(Instant.parse("2026-11-06T08:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
        }
    }

    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private TechnicianRepository technicianRepository;
    @Autowired private RepairOrderRepository repairOrderRepository;
    @Autowired private TechnicianAssignmentRepository assignmentRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private JwtService jwtService;
    @Autowired private EntityManager entityManager;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private Employee firstTechnician;
    private Employee secondTechnician;
    private Employee receptionist;
    private RepairOrder firstOrder;
    private RepairOrder secondOrder;

    @BeforeEach
    void setUp() {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS BaoGia (
                MaBaoGia INT PRIMARY KEY,
                MaPhieuSuaChua INT NOT NULL,
                NgayLap TIMESTAMP NOT NULL,
                TongTien DECIMAL(18,2) NOT NULL DEFAULT 0,
                TrangThai NVARCHAR(50) NOT NULL,
                NgayXacNhan TIMESTAMP
            )
            """);
        jdbc.execute("ALTER TABLE KyThuatVien ADD COLUMN IF NOT EXISTS GioiHanXe INT DEFAULT 2 NOT NULL");
        jdbc.execute("CREATE TABLE IF NOT EXISTS CaLamKyThuatVien(Id INT PRIMARY KEY,TenCa NVARCHAR(100),BatDau TIME,KetThuc TIME,IsActive BOOLEAN DEFAULT TRUE)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS LichLamKyThuatVien(MaKyThuatVien INT,Ngay DATE,MaCa INT)");
        firstTechnician = saveEmployee("KÃƒÂ¡Ã‚Â»Ã‚Â¹ thuÃƒÂ¡Ã‚ÂºÃ‚Â­t viÃƒÆ’Ã‚Âªn A", true);
        secondTechnician = saveEmployee("KÃƒÂ¡Ã‚Â»Ã‚Â¹ thuÃƒÂ¡Ã‚ÂºÃ‚Â­t viÃƒÆ’Ã‚Âªn B", true);
        receptionist = saveEmployee("LÃƒÂ¡Ã‚Â»Ã¢â‚¬Â¦ tÃƒÆ’Ã‚Â¢n", false);
        firstOrder = saveOrder(1);
        secondOrder = saveOrder(2);
        jdbc.update("MERGE INTO CaLamKyThuatVien(Id,TenCa,BatDau,KetThuc,IsActive) KEY(Id) VALUES (1,'Ca sáng','08:00:00','12:00:00',TRUE),(2,'Ca chiều','13:00:00','19:00:00',TRUE),(3,'Ca cũ','17:00:00','19:00:00',FALSE)");
        for (var employee:java.util.List.of(firstTechnician,secondTechnician))
            jdbc.update("INSERT INTO LichLamKyThuatVien VALUES (?,?,2)",employee.getId(),java.time.LocalDate.of(2026,11,6));
        jdbc.update("INSERT INTO BaoGia (MaBaoGia, MaPhieuSuaChua, TrangThai, NgayLap) VALUES (?,?,'DA_XAC_NHAN',CURRENT_TIMESTAMP),(?,?,'DA_XAC_NHAN',CURRENT_TIMESTAMP)", firstOrder.getId(), firstOrder.getId(), secondOrder.getId(), secondOrder.getId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANAGER"})
    void managerRolesCanListAndAssignMultipleTechnicians(String role) throws Exception {
        mockMvc.perform(get("/api/technicians/shifts").with(user("manager").roles(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("Ca sáng"))
                .andExpect(jsonPath("$.data[1].name").value("Ca chiều"));
        mockMvc.perform(get("/api/technicians").with(user("manager").roles(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(firstTechnician.getId()));
        mockMvc.perform(get(assignmentsUrl(firstOrder)).with(user("manager").roles(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
        mockMvc.perform(post(assignmentsUrl(firstOrder)).with(user("manager").roles(role))
                        .contentType(APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of(
                                "technicianId", firstTechnician.getId(), "notes", "  KiÃƒÂ¡Ã‚Â»Ã†â€™m tra phanh  "))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.repairOrderId").value(firstOrder.getId()))
                .andExpect(jsonPath("$.data.technician.fullName").value(firstTechnician.getFullName()))
                .andExpect(jsonPath("$.data.assignedAt").isString())
                .andExpect(jsonPath("$.data.notes").value("KiÃƒÂ¡Ã‚Â»Ã†â€™m tra phanh"));
        mockMvc.perform(post(assignmentsUrl(firstOrder)).with(user("manager").roles(role))
                        .contentType(APPLICATION_JSON).content(request(secondTechnician.getId())))
                .andExpect(status().isCreated());
        entityManager.clear();
        mockMvc.perform(get(assignmentsUrl(firstOrder)).with(user("manager").roles(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].technician.id").value(firstTechnician.getId()))
                .andExpect(jsonPath("$.data[1].technician.id").value(secondTechnician.getId()));
        assertEquals(2, assignmentRepository.count());
        assertEquals("DANG_SUA", repairOrderRepository.findById(firstOrder.getId()).orElseThrow().getStatus());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void scheduleRejectsThirdOrDuplicateShiftAndStillAllowsBothShifts() throws Exception {
        var url="/api/technicians/"+firstTechnician.getId()+"/schedule";
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                .contentType(APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of(
                        "date","2026-11-06","shiftIds",java.util.List.of(1,2,1),"vehicleLimit",2))))
                .andExpect(status().isConflict());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                .contentType(APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of(
                        "date","2026-11-06","shiftIds",java.util.List.of(1,1),"vehicleLimit",2))))
                .andExpect(status().isConflict());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                .contentType(APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of(
                        "date","2026-11-06","shiftIds",java.util.List.of(1,2),"vehicleLimit",2))))
                .andExpect(status().isOk());
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM LichLamKyThuatVien WHERE MaKyThuatVien=? AND Ngay='2026-11-06'",Integer.class,firstTechnician.getId()));
        mockMvc.perform(post("/api/technicians/shifts").with(user("manager").roles("MANAGER"))
                .contentType(APPLICATION_JSON).content("{\"name\":\"Ca thứ ba\",\"start\":\"19:00\",\"end\":\"20:00\"}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void duplicateAssignmentReturnsConflictWithoutOverwriting() throws Exception {
        TechnicianAssignment original = saveAssignment(firstOrder, firstTechnician, "Ghi chÃƒÆ’Ã‚Âº ban Ãƒâ€žÃ¢â‚¬ËœÃƒÂ¡Ã‚ÂºÃ‚Â§u");
        mockMvc.perform(post(assignmentsUrl(firstOrder)).contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "technicianId", firstTechnician.getId(), "notes", "KhÃƒÆ’Ã‚Â´ng Ãƒâ€žÃ¢â‚¬ËœÃƒâ€ Ã‚Â°ÃƒÂ¡Ã‚Â»Ã‚Â£c ghi Ãƒâ€žÃ¢â‚¬ËœÃƒÆ’Ã‚Â¨"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("K\u1ef9 thu\u1eadt vi\u00ean \u0111\u00e3 \u0111\u01b0\u1ee3c ph\u00e2n c\u00f4ng cho phi\u1ebfu s\u1eeda ch\u1eefa n\u00e0y."));
        entityManager.clear();
        TechnicianAssignment saved = assignmentRepository.findById(original.getId()).orElseThrow();
        assertEquals("Ghi chÃƒÆ’Ã‚Âº ban Ãƒâ€žÃ¢â‚¬ËœÃƒÂ¡Ã‚ÂºÃ‚Â§u", saved.getNotes());
        assertEquals(original.getAssignedAt(), saved.getAssignedAt());
        assertEquals(1, assignmentRepository.count());
    }

    @Test
    void newAssignmentWithAnExistingKeyInsertsInsteadOfMerging() {
        saveAssignment(firstOrder, firstTechnician, "Ghi chÃƒÆ’Ã‚Âº ban Ãƒâ€žÃ¢â‚¬ËœÃƒÂ¡Ã‚ÂºÃ‚Â§u");
        entityManager.clear();
        assertThrows(DataIntegrityViolationException.class,
                () -> saveAssignment(firstOrder, firstTechnician, "KhÃƒÆ’Ã‚Â´ng Ãƒâ€žÃ¢â‚¬ËœÃƒâ€ Ã‚Â°ÃƒÂ¡Ã‚Â»Ã‚Â£c ghi Ãƒâ€žÃ¢â‚¬ËœÃƒÆ’Ã‚Â¨"));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void missingRepairOrderReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/repair-orders/2147483647/technicians"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Kh\u00f4ng t\u00ecm th\u1ea5y phi\u1ebfu s\u1eeda ch\u1eefa."));
        mockMvc.perform(post("/api/repair-orders/2147483647/technicians")
                        .contentType(APPLICATION_JSON).content(request(firstTechnician.getId())))
                .andExpect(status().isNotFound());
        assertEquals(0, assignmentRepository.count());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void missingTechnicianAndOrdinaryEmployeeCannotBeAssigned() throws Exception {
        for (int id : new int[]{2147483647, receptionist.getId()}) {
            mockMvc.perform(post(assignmentsUrl(firstOrder)).contentType(APPLICATION_JSON).content(request(id)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Kh\u00f4ng t\u00ecm th\u1ea5y k\u1ef9 thu\u1eadt vi\u00ean."));
        }
        assertEquals(0, assignmentRepository.count());
    }

    @ParameterizedTest
    @WithMockUser(roles = "MANAGER")
    @ValueSource(strings = {"{}", "{\"technicianId\":0}", "{\"technicianId\":-1}",
            "{\"technicianId\":\"abc\"}", "{invalid"})
    void invalidAssignmentReturnsBadRequest(String request) throws Exception {
        mockMvc.perform(post(assignmentsUrl(firstOrder)).contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        assertEquals(0, assignmentRepository.count());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void notesMustFitSqlColumn() throws Exception {
        mockMvc.perform(post(assignmentsUrl(firstOrder)).contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "technicianId", firstTechnician.getId(), "notes", "a".repeat(501)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.notes").exists());
        assertEquals(0, assignmentRepository.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER", "TECHNICIAN", "RECEPTIONIST", "WAREHOUSE"})
    void nonManagersCannotAssignOrSeeAllAssignments(String role) throws Exception {
        mockMvc.perform(get("/api/technicians").with(user("reader").roles(role)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(assignmentsUrl(firstOrder)).with(user("reader").roles(role)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(assignmentsUrl(firstOrder)).with(user("reader").roles(role))
                        .contentType(APPLICATION_JSON).content(request(firstTechnician.getId())))
                .andExpect(status().isForbidden());
        assertEquals(0, assignmentRepository.count());
    }

    @Test
    void anonymousRequestsAreUnauthorized() throws Exception {
        mockMvc.perform(get("/api/technicians")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/technicians/me/repair-orders")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(assignmentsUrl(firstOrder))).andExpect(status().isUnauthorized());
        mockMvc.perform(post(assignmentsUrl(firstOrder)).contentType(APPLICATION_JSON)
                        .content(request(firstTechnician.getId())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtIdentifiesTechnicianAndCannotBeOverriddenByQueryParameter() throws Exception {
        Account firstAccount = saveAccount(firstTechnician, "technician-a");
        Account secondAccount = saveAccount(secondTechnician, "technician-b");
        saveAssignment(firstOrder, firstTechnician, "CÃƒÆ’Ã‚Â´ng viÃƒÂ¡Ã‚Â»Ã¢â‚¬Â¡c A");
        saveAssignment(secondOrder, secondTechnician, "CÃƒÆ’Ã‚Â´ng viÃƒÂ¡Ã‚Â»Ã¢â‚¬Â¡c B");
        mockMvc.perform(get("/api/technicians/me/repair-orders")
                        .header("Authorization", "Bearer " + jwtService.generateToken(firstAccount))
                        .param("technicianId", secondTechnician.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].repairOrderId").value(firstOrder.getId()))
                .andExpect(jsonPath("$.data[0].receptionId").value(firstOrder.getReceptionId()))
                .andExpect(jsonPath("$.data[0].notes").value("CÃƒÆ’Ã‚Â´ng viÃƒÂ¡Ã‚Â»Ã¢â‚¬Â¡c A"))
                .andExpect(jsonPath("$.data[0].status").value("DANG_SUA"));
        mockMvc.perform(get("/api/technicians/me/repair-orders")
                        .header("Authorization", "Bearer " + jwtService.generateToken(secondAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].repairOrderId").value(secondOrder.getId()));
    }

    @Test
    void technicianWithNoAssignmentsGetsEmptyList() throws Exception {
        Account account = saveAccount(firstTechnician, "technician-empty");
        mockMvc.perform(get("/api/technicians/me/repair-orders")
                        .header("Authorization", "Bearer " + jwtService.generateToken(account)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void disabledAccountCannotUsePreviouslyIssuedToken() throws Exception {
        Account account = saveAccount(firstTechnician, "technician-disabled");
        String token = jwtService.generateToken(account);
        account.setActive(false);
        accountRepository.saveAndFlush(account);
        mockMvc.perform(get("/api/technicians/me/repair-orders").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void technicianRoleWithoutTechnicianRecordIsForbidden() throws Exception {
        Account account = saveAccount(receptionist, "invalid-technician-mapping");
        mockMvc.perform(get("/api/technicians/me/repair-orders")
                        .header("Authorization", "Bearer " + jwtService.generateToken(account)))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER", "RECEPTIONIST", "WAREHOUSE", "MANAGER", "ADMIN"})
    void myWorkEndpointIsOnlyForTechnicians(String role) throws Exception {
        mockMvc.perform(get("/api/technicians/me/repair-orders").with(user("not-technician").roles(role)))
                .andExpect(status().isForbidden());
    }

    @Test
    void workloadRejectsThirdVehicleAndReleasesCompletedVehicle() throws Exception {
        firstOrder.setStatus("MOI_TAO"); secondOrder.setStatus("DANG_KIEM_TRA");
        repairOrderRepository.saveAllAndFlush(java.util.List.of(firstOrder,secondOrder));
        saveAssignment(firstOrder,firstTechnician,null);
        saveAssignment(secondOrder,firstTechnician,null);
        var third=saveOrder(3); third.setStatus("MOI_TAO"); repairOrderRepository.saveAndFlush(third);
        mockMvc.perform(post(assignmentsUrl(third)).with(user("manager").roles("MANAGER"))
                .contentType(APPLICATION_JSON).content(request(firstTechnician.getId())))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/technicians/workload?date=2026-11-06").with(user("manager").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(secondTechnician.getId()))
                .andExpect(jsonPath("$.data[0].status").value("Còn trống"))
                .andExpect(jsonPath("$.data[1].activeVehicles").value(2))
                .andExpect(jsonPath("$.data[1].status").value("Đang bận"));
        firstOrder.setStatus("HOAN_TAT"); repairOrderRepository.saveAndFlush(firstOrder);
        mockMvc.perform(post(assignmentsUrl(third)).with(user("manager").roles("MANAGER"))
                .contentType(APPLICATION_JSON).content(request(firstTechnician.getId())))
                .andExpect(status().isCreated());
    }

    @Test
    void technicianWithoutShiftCannotBeAssigned() throws Exception {
        jdbc.update("DELETE FROM LichLamKyThuatVien WHERE MaKyThuatVien=?",firstTechnician.getId());
        mockMvc.perform(post(assignmentsUrl(firstOrder)).with(user("manager").roles("MANAGER"))
                .contentType(APPLICATION_JSON).content(request(firstTechnician.getId())))
                .andExpect(status().isConflict());
        assertEquals(0,assignmentRepository.count());
    }

    @Test
    void customerCannotReadWorkloadOrChangeSchedule() throws Exception {
        mockMvc.perform(get("/api/technicians/workload").with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/technicians/{id}/schedule",firstTechnician.getId())
                .with(user("customer").roles("CUSTOMER")).contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("date","2026-11-06","shiftIds",java.util.List.of(1),"vehicleLimit",2))))
                .andExpect(status().isForbidden());
    }

    private String assignmentsUrl(RepairOrder order) {
        return "/api/repair-orders/" + order.getId() + "/technicians";
    }

    private String request(int technicianId) throws Exception {
        return objectMapper.writeValueAsString(Map.of("technicianId", technicianId));
    }

    private Employee saveEmployee(String name, boolean technician) {
        Employee employee = new Employee();
        employee.setFullName(name);
        employee.setPosition(technician ? "KÃƒÂ¡Ã‚Â»Ã‚Â¹ thuÃƒÂ¡Ã‚ÂºÃ‚Â­t viÃƒÆ’Ã‚Âªn" : "LÃƒÂ¡Ã‚Â»Ã¢â‚¬Â¦ tÃƒÆ’Ã‚Â¢n");
        employee = employeeRepository.saveAndFlush(employee);
        if (technician) {
            Technician record = new Technician();
            record.setEmployeeId(employee.getId());
            technicianRepository.saveAndFlush(record);
        }
        return employee;
    }

    private RepairOrder saveOrder(int receptionId) {
        RepairOrder order = new RepairOrder();
        order.setReceptionId(receptionId);
        order.setCreatedAt(LocalDateTime.of(2026, 9, 29, 8, 0));
        order.setStatus("DANG_SUA");
        return repairOrderRepository.saveAndFlush(order);
    }

    private TechnicianAssignment saveAssignment(RepairOrder order, Employee technician, String notes) {
        TechnicianAssignment assignment = new TechnicianAssignment();
        assignment.setId(new TechnicianAssignmentId(order.getId(), technician.getId()));
        assignment.setAssignedAt(LocalDateTime.of(2026, 9, 29, 9, 0));
        assignment.setNotes(notes);
        return assignmentRepository.saveAndFlush(assignment);
    }

    private Account saveAccount(Employee employee, String username) {
        Account account = new Account();
        account.setUsername(username);
        account.setEmployeeId(employee.getId());
        account.setPasswordHash("unused-in-jwt-test");
        account.setRole(AccountRole.TECHNICIAN);
        return accountRepository.saveAndFlush(account);
    }
}
