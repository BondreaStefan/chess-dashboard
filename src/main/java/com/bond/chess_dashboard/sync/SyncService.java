package com.bond.chess_dashboard.sync;

import java.time.Duration;
import java.time.Instant;
import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import com.bond.chess_dashboard.game.GameSource;
import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.game.GameService;
import com.bond.chess_dashboard.student.dto.StudentResponse;
import com.bond.chess_dashboard.common.exception.InvalidPgnException;

@Service
public class SyncService {

    private static final Logger log = LoggerFactory.getLogger(SyncService.class);
    private static final Duration INITIAL_HISTORY = Duration.ofDays(730);
    private static final Duration OVERLAP = Duration.ofDays(2);

    private final SyncStateStore stateStore;
    private final LichessClient lichessClient;
    private final GameService gameService;
    private final Clock clock;

    public SyncService(SyncStateStore stateStore, LichessClient lichessClient, GameService gameService, Clock clock) {
        this.stateStore = stateStore;
        this.lichessClient = lichessClient;
        this.gameService = gameService;
        this.clock = clock;
    }

    public void syncLichess(StudentResponse student) {
        if (student.lichessUsername() == null) {
            return;
        }
        Instant startedAt = clock.instant();
        stateStore.tryStart(student.id(), Platform.LICHESS, startedAt).ifPresent(claim -> runLichess(student, claim, startedAt));
    }

    void runLichess(StudentResponse student, SyncClaim claim, Instant startedAt) {
        log.info("Running Lichess sync on thread {}", Thread.currentThread().getName());
        
        Instant since = claim.previousSyncedAt() == null
                ? startedAt.minus(INITIAL_HISTORY)
                : claim.previousSyncedAt().minus(OVERLAP);

        try {
            String pgn = lichessClient.fetchGames(student.lichessUsername(), since);
            if (pgn != null && !pgn.isBlank()) {
                gameService.importFromPlatform(student, GameSource.LICHESS, pgn);
            }
            stateStore.succeed(claim.syncId(), startedAt);
        } catch (RuntimeException e) {
            log.warn("Lichess sync failed for student {}", student.id(), e);
            stateStore.fail(claim.syncId(), describe(e));
        }
    }

    private String describe(RuntimeException e) {
        if (e instanceof PlatformAccountNotFoundException || e instanceof InvalidPgnException) {
            return e.getMessage();
        } else if (e instanceof HttpClientErrorException.TooManyRequests) {
            return "Lichess rate limit reached; will retry on the next sync";
        }
        return "Unexpected error while syncing";
    }
}
