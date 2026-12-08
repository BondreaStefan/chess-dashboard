package com.bond.chess_dashboard.sync;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.bond.chess_dashboard.auth.JwtService;
import com.bond.chess_dashboard.auth.dto.AuthenticatedCoach;
import com.bond.chess_dashboard.coach.Role;
import com.bond.chess_dashboard.common.config.SecurityConfig;
import com.bond.chess_dashboard.common.exception.ResourceNotFoundException;
import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.student.StudentService;
import com.bond.chess_dashboard.student.dto.StudentResponse;
import com.bond.chess_dashboard.sync.dto.SyncStatusResponse;

@WebMvcTest(SyncController.class)
@Import(SecurityConfig.class)
class SyncControllerTest {

    private static final AuthenticatedCoach COACH =
            new AuthenticatedCoach(1L, "coach@example.com", Role.COACH);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StudentService studentService;

    @MockitoBean
    private SyncCoordinator syncCoordinator;

    @MockitoBean
    private SyncStateStore stateStore;

    @MockitoBean
    private JwtService jwtService;

    private static StudentResponse student() {
        return new StudentResponse(2L, "Stefan", "Bondrea", "stefan@example.com",
                COACH.id(), "VipStef", null, null, null);
    }

    @Test
    void startsSyncAndReturnsRunningStatus() throws Exception {
        StudentResponse student = student();
        when(studentService.getStudentById(2L, COACH)).thenReturn(student);
        when(stateStore.getStatuses(2L)).thenReturn(List.of(
                new SyncStatusResponse(Platform.LICHESS, SyncStatus.RUNNING, null, null)));

        mockMvc.perform(post("/api/v1/students/2/sync").with(asCoach()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$[0].platform").value("LICHESS"))
                .andExpect(jsonPath("$[0].status").value("RUNNING"))
                .andExpect(jsonPath("$[0].lastError").doesNotExist());

        verify(syncCoordinator).requestSync(student);
    }

    @Test
    void returnsCurrentSyncStatus() throws Exception {
        when(studentService.getStudentById(2L, COACH)).thenReturn(student());
        when(stateStore.getStatuses(2L)).thenReturn(List.of(
                new SyncStatusResponse(Platform.LICHESS, SyncStatus.OK,
                        Instant.parse("2026-12-08T09:00:00Z"), null)));

        mockMvc.perform(get("/api/v1/students/2/sync").with(asCoach()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("OK"))
                .andExpect(jsonPath("$[0].lastSyncedAt").value("2026-12-08T09:00:00Z"));

        verifyNoInteractions(syncCoordinator);
    }

    @Test
    void returnsFailureMessage() throws Exception {
        when(studentService.getStudentById(2L, COACH)).thenReturn(student());
        when(stateStore.getStatuses(2L)).thenReturn(List.of(
                new SyncStatusResponse(Platform.LICHESS, SyncStatus.FAILED, null,
                        "LICHESS account 'VipStef' not found")));

        mockMvc.perform(get("/api/v1/students/2/sync").with(asCoach()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].lastError").value("LICHESS account 'VipStef' not found"));
    }

    @Test
    void doesNotSyncStudentOfAnotherCoach() throws Exception {
        when(studentService.getStudentById(9L, COACH))
                .thenThrow(new ResourceNotFoundException("Student", 9L));

        mockMvc.perform(post("/api/v1/students/9/sync").with(asCoach()))
                .andExpect(status().isNotFound());

        verifyNoInteractions(syncCoordinator, stateStore);
    }

    @Test
    void rejectsUnauthenticatedRequest() throws Exception {
        mockMvc.perform(post("/api/v1/students/2/sync"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(studentService, syncCoordinator, stateStore);
    }

    private static RequestPostProcessor asCoach() {
        return authentication(new UsernamePasswordAuthenticationToken(
                COACH, null, List.of(new SimpleGrantedAuthority("ROLE_COACH"))));
    }
}