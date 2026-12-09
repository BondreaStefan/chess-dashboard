package com.bond.chess_dashboard.sync;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bond.chess_dashboard.student.StudentAccountsChanged;
import com.bond.chess_dashboard.game.Platform;

@Component
class StudentAccountsListener {

    private static final Logger log = LoggerFactory.getLogger(StudentAccountsListener.class);

    private final SyncStateStore stateStore;
    private final SyncCoordinator syncCoordinator;
    
    StudentAccountsListener(SyncStateStore stateStore, SyncCoordinator syncCoordinator) {
        this.stateStore = stateStore;
        this.syncCoordinator = syncCoordinator;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onAccountsChanged(StudentAccountsChanged event) {
        try {
            if (event.lichessChanged()) {
                stateStore.reset(event.studentResponse().id(), Platform.LICHESS);
            }
            if (event.chessComChanged()) {
                stateStore.reset(event.studentResponse().id(), Platform.CHESS_COM);
            }
            syncCoordinator.requestSync(event.studentResponse());
        } catch (RuntimeException e) {
            log.warn("Could not start sync for student {}", event.studentResponse().id(), e);
        }
    }
}
