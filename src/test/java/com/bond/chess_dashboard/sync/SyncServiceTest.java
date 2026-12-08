package com.bond.chess_dashboard.sync;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.InOrder;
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

    @Mock
    private SyncStateStore stateStore;
    @Mock
    private LichessClient lichessClient;
    @Mock
    private ChessComClient chessComClient;
    @Mock
    private GameService gameService;

    private SyncService syncService;

    @BeforeEach
    void setUp() {
        syncService = new SyncService(stateStore, lichessClient, chessComClient, gameService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static StudentResponse lichessStudent(String lichessUsername) {
        return new StudentResponse(1L, "Andrei", "Ionescu", "andrei@example.com",
                2L, lichessUsername, null, null, null);
    }

    private static StudentResponse chessComStudent(String chessComUsername) {
        return new StudentResponse(1L, "Andrei", "Ionescu", "andrei@example.com",
                2L, null, chessComUsername, null, null);
    }

    private static SyncClaim claim(String lastArchive, String etag) {
        return new SyncClaim(7L, null, lastArchive, etag);
    }

    @Test
    void skipsStudentWithoutLichessAccount() {
        syncService.syncLichess(lichessStudent(null));

        verifyNoInteractions(stateStore, lichessClient, gameService);
    }

    @Test
    void doesNothingWhenSyncIsAlreadyRunning() {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW)).thenReturn(Optional.empty());

        syncService.syncLichess(lichessStudent("VipStef"));

        verifyNoInteractions(lichessClient, gameService);
        verify(stateStore, never()).succeed(any(), any());
    }

    @Test
    void firstSyncFetchesLast24Months() {
        StudentResponse student = lichessStudent("VipStef");
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW))
                .thenReturn(Optional.of(new SyncClaim(7L, null, null, null)));
        when(lichessClient.fetchGames("VipStef", Instant.parse("2025-01-01T00:00:00Z"))).thenReturn(PGN);

        syncService.syncLichess(student);

        verify(gameService).importFromPlatform(student, GameSource.LICHESS, PGN);
        verify(stateStore).succeed(7L, NOW);
    }

    @Test
    void laterSyncOverlapsPreviousRun() {
        Instant previous = NOW.minus(Duration.ofDays(1));
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW))
                .thenReturn(Optional.of(new SyncClaim(7L, previous, null, null)));
        when(lichessClient.fetchGames("VipStef", previous.minus(Duration.ofDays(2)))).thenReturn(PGN);

        syncService.syncLichess(lichessStudent("VipStef"));

        verify(stateStore).succeed(7L, NOW);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void treatsEmptyResponseAsSuccess(String response) {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW))
                .thenReturn(Optional.of(new SyncClaim(7L, null, null, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any())).thenReturn(response);

        syncService.syncLichess(lichessStudent("VipStef"));

        verifyNoInteractions(gameService);
        verify(stateStore).succeed(7L, NOW);
    }

    @Test
    void marksMissingAccountAsFailed() {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW))
                .thenReturn(Optional.of(new SyncClaim(7L, null, null, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any()))
                .thenThrow(new PlatformAccountNotFoundException(Platform.LICHESS, "VipStef"));

        syncService.syncLichess(lichessStudent("VipStef"));

        verify(stateStore).fail(eq(7L), contains("VipStef"));
        verify(stateStore, never()).succeed(any(), any());
    }

    @Test
    void explainsRateLimit() {
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW))
                .thenReturn(Optional.of(new SyncClaim(7L, null, null, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any())).thenThrow(
                HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests",
                        HttpHeaders.EMPTY, new byte[0], null));

        syncService.syncLichess(lichessStudent("VipStef"));

        verify(stateStore).fail(eq(7L), contains("rate limit"));
    }

    @Test
    void hidesDetailsOfUnexpectedErrors() {
        StudentResponse student = lichessStudent("VipStef");
        when(stateStore.tryStart(1L, Platform.LICHESS, NOW))
                .thenReturn(Optional.of(new SyncClaim(7L, null, null, null)));
        when(lichessClient.fetchGames(eq("VipStef"), any())).thenReturn(PGN);
        when(gameService.importFromPlatform(student, GameSource.LICHESS, PGN))
                .thenThrow(new IllegalStateException("ERROR: duplicate key value violates unique constraint"));

        syncService.syncLichess(student);

        verify(stateStore).fail(7L, "Unexpected error while syncing");
    }

    @Test
    void skipsStudentWithoutChessComAccount() {
        syncService.syncChessCom(chessComStudent(null));

        verifyNoInteractions(stateStore, chessComClient, gameService);
    }

    @Test
    void firstChessComSyncFetchesLast24Months() {
        StudentResponse student = chessComStudent("S-Bondrea");
        when(stateStore.tryStart(1L, Platform.CHESS_COM, NOW)).thenReturn(Optional.of(claim(null, null)));
        when(chessComClient.fetchArchives("S-Bondrea")).thenReturn(List.of(
                YearMonth.of(2024, 12), YearMonth.of(2025, 1), YearMonth.of(2026, 12)));
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2025, 1), null))
                .thenReturn(MonthResult.changed("PGN-JAN", "E1"));
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2026, 12), null))
                .thenReturn(MonthResult.changed("PGN-DEC", "E2"));

        syncService.syncChessCom(student);

        verify(chessComClient, never()).fetchMonth("S-Bondrea", YearMonth.of(2024, 12), null);
        verify(gameService).importFromPlatform(student, GameSource.CHESS_COM, "PGN-JAN");
        verify(gameService).importFromPlatform(student, GameSource.CHESS_COM, "PGN-DEC");

        InOrder inOrder = inOrder(stateStore);
        inOrder.verify(stateStore).recordArchive(7L, "2025/01", "E1");
        inOrder.verify(stateStore).recordArchive(7L, "2026/12", "E2");
        inOrder.verify(stateStore).succeed(7L, NOW);
    }

    @Test
    void laterChessComSyncResumesFromLastArchiveWithEtag() {
        StudentResponse student = chessComStudent("S-Bondrea");
        when(stateStore.tryStart(1L, Platform.CHESS_COM, NOW))
                .thenReturn(Optional.of(claim("2026/11", "E-OLD")));
        when(chessComClient.fetchArchives("S-Bondrea")).thenReturn(List.of(
                YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)));
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2026, 11), "E-OLD"))
                .thenReturn(MonthResult.unchanged());
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2026, 12), null))
                .thenReturn(MonthResult.changed("PGN-DEC", "E-NEW"));

        syncService.syncChessCom(student);

        verify(chessComClient, never()).fetchMonth(eq("S-Bondrea"), eq(YearMonth.of(2026, 10)), any());
        verify(gameService).importFromPlatform(student, GameSource.CHESS_COM, "PGN-DEC");
        verify(stateStore).recordArchive(7L, "2026/12", "E-NEW");
        verify(stateStore, never()).recordArchive(7L, "2026/11", null);
        verify(stateStore).succeed(7L, NOW);
    }

    @Test
    void unchangedMonthImportsAndRecordsNothing() {
        when(stateStore.tryStart(1L, Platform.CHESS_COM, NOW))
                .thenReturn(Optional.of(claim("2026/12", "E1")));
        when(chessComClient.fetchArchives("S-Bondrea")).thenReturn(List.of(YearMonth.of(2026, 12)));
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2026, 12), "E1"))
                .thenReturn(MonthResult.unchanged());

        syncService.syncChessCom(chessComStudent("S-Bondrea"));

        verifyNoInteractions(gameService);
        verify(stateStore, never()).recordArchive(any(), any(), any());
        verify(stateStore).succeed(7L, NOW);
    }

    @Test
    void recordsMonthWithoutStandardGamesButImportsNothing() {
        when(stateStore.tryStart(1L, Platform.CHESS_COM, NOW))
                .thenReturn(Optional.of(claim("2026/12", null)));
        when(chessComClient.fetchArchives("S-Bondrea")).thenReturn(List.of(YearMonth.of(2026, 12)));
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2026, 12), null))
                .thenReturn(MonthResult.changed("", "E1"));

        syncService.syncChessCom(chessComStudent("S-Bondrea"));

        verifyNoInteractions(gameService);
        verify(stateStore).recordArchive(7L, "2026/12", "E1");
    }

    @Test
    void keepsProgressOfEarlierMonthsWhenLaterMonthFails() {
        StudentResponse student = chessComStudent("S-Bondrea");
        when(stateStore.tryStart(1L, Platform.CHESS_COM, NOW)).thenReturn(Optional.of(claim(null, null)));
        when(chessComClient.fetchArchives("S-Bondrea")).thenReturn(List.of(
                YearMonth.of(2026, 11), YearMonth.of(2026, 12)));
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2026, 11), null))
                .thenReturn(MonthResult.changed("PGN-NOV", "E1"));
        when(chessComClient.fetchMonth("S-Bondrea", YearMonth.of(2026, 12), null))
                .thenThrow(new IllegalStateException("connection reset"));

        syncService.syncChessCom(student);

        verify(gameService).importFromPlatform(student, GameSource.CHESS_COM, "PGN-NOV");
        verify(stateStore).recordArchive(7L, "2026/11", "E1");
        verify(stateStore).fail(7L, "Unexpected error while syncing");
        verify(stateStore, never()).succeed(any(), any());
    }

    @Test
    void marksMissingChessComAccountAsFailed() {
        when(stateStore.tryStart(1L, Platform.CHESS_COM, NOW)).thenReturn(Optional.of(claim(null, null)));
        when(chessComClient.fetchArchives("S-Bondrea"))
                .thenThrow(new PlatformAccountNotFoundException(Platform.CHESS_COM, "S-Bondrea"));

        syncService.syncChessCom(chessComStudent("S-Bondrea"));

        verify(stateStore).fail(eq(7L), contains("S-Bondrea"));
        verifyNoInteractions(gameService);
    }
}
