package com.bond.chess_dashboard.sync;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.student.StudentAccountsChanged;
import com.bond.chess_dashboard.student.dto.StudentResponse;

@ExtendWith(MockitoExtension.class)
class StudentAccountsListenerTest {

    private static final StudentResponse STUDENT = new StudentResponse(2L, "Stefan", "Bondrea",
            "stefan@example.com", 1L, "VipStef", "S-Bondrea", null, null);

    @Mock private SyncStateStore stateStore;
    @Mock private SyncCoordinator syncCoordinator;

    private StudentAccountsListener listener;

    @BeforeEach
    void setUp() {
        listener = new StudentAccountsListener(stateStore, syncCoordinator);
    }

    @Test
    void resetsOnlyTheChangedPlatformThenStartsSync() {
        listener.onAccountsChanged(new StudentAccountsChanged(STUDENT, true, false));

        verify(stateStore).reset(2L, Platform.LICHESS);
        verify(stateStore, never()).reset(any(), eq(Platform.CHESS_COM));
        verify(syncCoordinator).requestSync(STUDENT);
    }

    @Test
    void resetsBothPlatformsWhenBothChanged() {
        listener.onAccountsChanged(new StudentAccountsChanged(STUDENT, true, true));

        verify(stateStore).reset(2L, Platform.LICHESS);
        verify(stateStore).reset(2L, Platform.CHESS_COM);
        verify(syncCoordinator).requestSync(STUDENT);
    }

    @Test
    void doesNotPropagateSyncFailures() {
        doThrow(new IllegalStateException("database unavailable"))
                .when(syncCoordinator).requestSync(STUDENT);

        assertThatCode(() -> listener.onAccountsChanged(new StudentAccountsChanged(STUDENT, true, false)))
                .doesNotThrowAnyException();
    }
}
