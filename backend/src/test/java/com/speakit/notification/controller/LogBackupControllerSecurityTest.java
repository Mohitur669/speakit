package com.speakit.notification.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.notification.dto.LogBackupResult;
import com.speakit.notification.service.LogBackupService;
import com.speakit.security.JwtService;
import com.speakit.user.repository.UserSessionProjection;
import com.speakit.user.service.UserSessionCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LogBackupControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LogBackupService logBackupService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserSessionCacheService userSessionCacheService;

    private String todayStr;

    @BeforeEach
    void setUp() {
        todayStr = LocalDate.now(ZoneId.of("Asia/Kolkata")).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));

        when(logBackupService.backupActiveLog(eq("manual"), anyString(), anyLong()))
                .thenReturn(LogBackupResult.builder().status("Completed").build());
        when(logBackupService.getZoneId()).thenReturn(ZoneId.of("Asia/Kolkata"));
        when(logBackupService.isR2Enabled()).thenReturn(true);
        when(logBackupService.findLogKeysForRange(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of("speakit-backend/2026/01-01-2026/test.log.gz"));
        when(logBackupService.recordDownloadAuditStart(anyString(), anyLong())).thenReturn(1L);
        when(logBackupService.createZipStream(any(), anyString(), anyString(), anyLong()))
                .thenReturn(out -> out.write("OK".getBytes()));
    }

    private UserSessionProjection stubJwtUser(String token, String username, Long userId, String role) {
        when(jwtService.extractUsername(token)).thenReturn(username);
        when(jwtService.extractSessionVersion(token)).thenReturn(1L);
        when(jwtService.isTokenValid(eq(token), any())).thenReturn(true);

        UserSessionProjection proj = mock(UserSessionProjection.class);
        when(proj.getId()).thenReturn(userId);
        when(proj.getSessionVersion()).thenReturn(1L);
        when(proj.getPlanType()).thenReturn(PlanType.FREE);
        when(proj.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(proj.getPlanExpiry()).thenReturn(LocalDateTime.now().plusDays(10));
        when(proj.getRole()).thenReturn(role);
        when(proj.getIsActive()).thenReturn(true);
        when(userSessionCacheService.getUserSession(username)).thenReturn(Optional.of(proj));
        return proj;
    }

    @Test
    void nonAdminUser_isForbiddenFromTriggeringManualBackup() throws Exception {
        stubJwtUser("user-jwt", "regularuser", 10L, "ROLE_USER");

        mockMvc.perform(post("/api/admin/logs/backup")
                        .header("Authorization", "Bearer user-jwt"))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonAdminUser_isForbiddenFromDownloadingLogs() throws Exception {
        stubJwtUser("user-jwt", "regularuser", 10L, "ROLE_USER");

        mockMvc.perform(get("/api/admin/logs/download")
                        .param("startDate", todayStr)
                        .param("endDate", todayStr)
                        .header("Authorization", "Bearer user-jwt"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminUser_canTriggerManualBackup() throws Exception {
        stubJwtUser("admin-jwt", "adminuser", 1L, "ROLE_ADMIN");

        mockMvc.perform(post("/api/admin/logs/backup")
                        .header("Authorization", "Bearer admin-jwt"))
                .andExpect(status().isOk());
    }

    @Test
    void adminUser_canDownloadLogs() throws Exception {
        stubJwtUser("admin-jwt", "adminuser", 1L, "ROLE_ADMIN");

        MvcResult result = mockMvc.perform(get("/api/admin/logs/download")
                        .param("startDate", todayStr)
                        .param("endDate", todayStr)
                        .header("Authorization", "Bearer admin-jwt"))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk());
    }
}
