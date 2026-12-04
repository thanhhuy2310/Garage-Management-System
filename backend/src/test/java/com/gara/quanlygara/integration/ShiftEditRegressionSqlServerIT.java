package com.gara.quanlygara.integration;

import com.gara.quanlygara.service.TechnicianWorkloadService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="RUN_SQLSERVER_IT",matches="true")
@SpringBootTest(properties={"app.jwt.secret=verification-secret-with-more-than-32-characters","spring.jpa.show-sql=false"})
@AutoConfigureMockMvc
@Transactional
class ShiftEditRegressionSqlServerIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired TechnicianWorkloadService workload;
    @Autowired MockMvc mvc;

    @Test
    void assignedShiftsMayTouchButCannotOverlapAfterEditing() throws Exception {
        assertTrue(jdbc.queryForObject("SELECT DB_NAME()",String.class)
                .matches("QuanLyGaraOTo_Verify_[0-9]{8}"), "Use a dedicated verification database");
        int employee=jdbc.queryForObject("INSERT INTO NhanVien(HoTen,ChucVu) OUTPUT INSERTED.MaNhanVien VALUES (N'KTV kiểm thử trùng ca',N'Kỹ thuật viên')",Integer.class);
        jdbc.update("INSERT INTO KyThuatVien(MaNhanVien) VALUES (?)",employee);
        int morning=jdbc.queryForObject("INSERT INTO CaLamKyThuatVien(TenCa,BatDau,KetThuc) OUTPUT INSERTED.Id VALUES (N'Ca kiểm thử A','08:00','12:00')",Integer.class);
        int afternoon=jdbc.queryForObject("INSERT INTO CaLamKyThuatVien(TenCa,BatDau,KetThuc) OUTPUT INSERTED.Id VALUES (N'Ca kiểm thử B','13:00','17:00')",Integer.class);
        LocalDate date=LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);
        workload.saveSchedule(employee,new TechnicianWorkloadService.ScheduleRequest(date,List.of(morning,afternoon),2));

        String url="/api/technicians/shifts/"+morning;
        mvc.perform(put(url).with(user("manager-test").roles("MANAGER")).contentType("application/json")
                .content("{\"name\":\"Ca kiểm thử A\",\"start\":\"08:00\",\"end\":\"13:00\"}"))
                .andExpect(status().isOk());
        mvc.perform(put(url).with(user("technician-test").roles("TECHNICIAN")).contentType("application/json")
                .content("{\"name\":\"Ca kiểm thử A\",\"start\":\"08:00\",\"end\":\"14:00\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put(url).with(user("manager-test").roles("MANAGER")).contentType("application/json")
                .content("{\"name\":\"Ca kiểm thử A\",\"start\":\"08:00\",\"end\":\"14:00\"}"))
                .andExpect(status().isConflict());
        var saved=workload.personalSchedule(employee,date);
        assertEquals(2,saved.size());
        assertEquals(LocalTime.of(13,0),saved.stream().filter(s->s.id().equals(morning)).findFirst().orElseThrow().end());
    }
}
