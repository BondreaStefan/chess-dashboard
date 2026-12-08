package com.bond.chess_dashboard.sync;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import com.bond.chess_dashboard.game.GameService;
import com.bond.chess_dashboard.game.GameSource;
import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.student.dto.StudentResponse;

@ExtendWith(MockitoExtension.class)
class SyncServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
    private static final String PGN = """
            [Event "rated blitz game"]
            [White "VipStef"]
            [Black "Opponent"]
            [Result "1-0"]

            1. e4 e5 1-0
            """;

    @Mock private SyncStateStore stateStore;
    @Mock private LichessClient lichessClient;
    @Mock private GameService gameService;

    private SyncService syncService;

    @BeforeEach
    void setUp() {
        syncService = new SyncService(stateStore, lichessClient, gameService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static StudentResponse student(String lichessUsername) {
        return new StudentResponse(1L, "Andrei", "Ionescu", "andrei@example.com",
                2L, lichessUsername, null, null, null);
    }

    @Test
    void skipsStudentWithoutLichessAccount() {
        syncService.syncLichess(student(null));

        verifyNoInteractions(stateStore, lichessClient, gameService);
    }

    @Test
    void doesNothingWhenSyncIsAlreadyRunning() {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.empty());

        syncService.syncLichess(student("VipStef"));

        verifyNoInteractions(lichessClient, gameService);
        verify(stateStore, never()).succeed(any(), any());
    }

    @Test
    void firstSyncFetchesTwoYearsOfGames() {
        StudentResponse student = student("VipStef");
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.of(new SyncClaim(7L, null)));
        when(lichessClient.fetchGames("VipStef", NOW.minus(Duration.ofDays(730)))).thenReturn(PGN);

        syncService.syncLichess(student);

        verify(gameService).importFromPlatform(student, GameSource.LICHESS, PGN);
        verify(stateStore).succeed(7L, NOW);
    }

    @Test
    void laterSyncOverlapsPreviousRun() {
        Instant previous = NOW.minus(Duration.ofDays(1));
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.of(new SyncClaim(7L, previous)));
        when(lichessClient.fetchGames("VipStef", previous.minus(Duration.ofDays(2)))).thenReturn(PGN);

        syncService.syncLichess(student("VipStef"));

        verify(stateStore).succeed(7L, NOW);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void treatsEmptyResponseAsSuccess(String response) {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.of(new SyncClaim(7L, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any())).thenReturn(response);

        syncService.syncLichess(student("VipStef"));

        verifyNoInteractions(gameService);
        verify(stateStore).succeed(7L, NOW);
    }

    @Test
    void marksMissingAccountAsFailed() {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.of(new SyncClaim(7L, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any()))
                .thenThrow(new PlatformAccountNotFoundException(Platform.LICHESS, "VipStef"));

        syncService.syncLichess(student("VipStef"));

        verify(stateStore).fail(eq(7L), contains("VipStef"));
        verify(stateStore, never()).succeed(any(), any());
    }

    @Test
    void explainsRateLimit() {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.of(new SyncClaim(7L, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any())).thenThrow(
                HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests",
                        HttpHeaders.EMPTY, new byte[0], null));

        syncService.syncLichess(student("VipStef"));

        verify(stateStore).fail(eq(7L), contains("rate limit"));
    }

    @Test
    void hidesDetailsOfUnexpectedErrors() {
        StudentResponse student = student("VipStef");
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.of(new SyncClaim(7L, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any())).thenReturn(PGN);
        when(gameService.importFromPlatform(student, GameSource.LICHESS, PGN))
                .thenThrow(new IllegalStateException("ERROR: duplicate key value violates unique constraint"));

        syncService.syncLichess(student);

        verify(stateStore).fail(7L, "Unexpected error while syncing");
    }
}
