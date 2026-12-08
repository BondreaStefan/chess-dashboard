package com.bond.chess_dashboard.sync;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;
import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.student.dto.StudentResponse;

@Component
class SyncCoordinator {

    private final SyncStateStore stateStore;
    private final SyncRunner syncRunner;
    private final Clock clock;

    SyncCoordinator(SyncStateStore stateStore, SyncRunner syncRunner, Clock clock) {
        this.stateStore = stateStore;
        this.syncRunner = syncRunner;
        this.clock = clock;
    }

    void requestSync(StudentResponse student) {
        Instant startedAt = clock.instant();

        if (student.lichessUsername() != null) {
            stateStore.tryStart(student.id(), Platform.LICHESS, startedAt)
                    .ifPresent(claim -> syncRunner.runLichessAsync(student, claim, startedAt));
        }
        if (student.chessComUsername() != null) {
            stateStore.tryStart(student.id(), Platform.CHESS_COM, startedAt)
                    .ifPresent(claim -> syncRunner.runChessComAsync(student, claim, startedAt));
        }
    }
}
