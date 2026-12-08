package com.bond.chess_dashboard.sync;

import java.time.Instant;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.bond.chess_dashboard.student.dto.StudentResponse;

@Component
class SyncRunner {

    private final SyncService syncService;

    SyncRunner(SyncService syncService) {
        this.syncService = syncService;
    }

    @Async
    void runLichessAsync(StudentResponse student, SyncClaim claim, Instant startedAt) {
        syncService.runLichess(student, claim, startedAt);
    }

    @Async
    void runChessComAsync(StudentResponse student, SyncClaim claim, Instant startedAt) {
        syncService.runChessCom(student, claim, startedAt);
    }
}
