package com.bond.chess_dashboard.sync;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bond.chess_dashboard.student.StudentService;
import com.bond.chess_dashboard.student.dto.StudentResponse;

@ExtendWith(MockitoExtension.class)
class DailySyncJobTest {

    private static final StudentResponse ANA = student(1L, "ana");
    private static final StudentResponse BOGDAN = student(2L, "bogdan");

    @Mock private StudentService studentService;
    @Mock private SyncService syncService;

    private DailySyncJob job;

    @BeforeEach
    void setUp() {
        job = new DailySyncJob(studentService, syncService);
    }

    private static StudentResponse student(Long id, String username) {
        return new StudentResponse(id, username, "Test", username + "@example.com",
                1L, username, username, null, null);
    }

    @Test
    void syncsEveryStudentOnBothPlatformsInOrder() {
        when(studentService.getStudentsWithOnlineAccounts()).thenReturn(List.of(ANA, BOGDAN));

        job.runDailySync();

        InOrder inOrder = inOrder(syncService);
        inOrder.verify(syncService).syncLichess(ANA);
        inOrder.verify(syncService).syncChessCom(ANA);
        inOrder.verify(syncService).syncLichess(BOGDAN);
        inOrder.verify(syncService).syncChessCom(BOGDAN);
    }

    @Test
    void continuesWithNextStudentAfterFailure() {
        when(studentService.getStudentsWithOnlineAccounts()).thenReturn(List.of(ANA, BOGDAN));
        doThrow(new IllegalStateException("database unavailable")).when(syncService).syncLichess(ANA);

        job.runDailySync();

        verify(syncService).syncLichess(BOGDAN);
        verify(syncService).syncChessCom(BOGDAN);
    }

    @Test
    void doesNothingWhenNoStudentHasAccounts() {
        when(studentService.getStudentsWithOnlineAccounts()).thenReturn(List.of());

        job.runDailySync();

        verifyNoInteractions(syncService);
    }
}