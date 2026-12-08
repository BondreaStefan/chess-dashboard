package com.bond.chess_dashboard.sync;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.Clock;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.util.StringUtils;

import com.bond.chess_dashboard.game.GameSource;
import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.game.GameService;
import com.bond.chess_dashboard.student.dto.StudentResponse;
import com.bond.chess_dashboard.common.exception.InvalidPgnException;

@Service
public class SyncService {

    private static final DateTimeFormatter ARCHIVE_MONTH = DateTimeFormatter.ofPattern("yyyy/MM");
    private static final int INITIAL_MONTHS = 24;
    private static final Logger log = LoggerFactory.getLogger(SyncService.class);
    private static final Duration OVERLAP = Duration.ofDays(2);

    private final SyncStateStore stateStore;
    private final LichessClient lichessClient;
    private final ChessComClient chessComClient;
    private final GameService gameService;
    private final Clock clock;

    public SyncService(SyncStateStore stateStore, LichessClient lichessClient, ChessComClient chessComClient,
            GameService gameService, Clock clock) {
        this.stateStore = stateStore;
        this.lichessClient = lichessClient;
        this.chessComClient = chessComClient;
        this.gameService = gameService;
        this.clock = clock;
    }

    public void syncLichess(StudentResponse student) {
        if (student.lichessUsername() == null) {
            return;
        }
        Instant startedAt = clock.instant();
        stateStore.tryStart(student.id(), Platform.LICHESS, startedAt)
                .ifPresent(claim -> runLichess(student, claim, startedAt));
    }

    void runLichess(StudentResponse student, SyncClaim claim, Instant startedAt) {
        log.info("Running Lichess sync on thread {}", Thread.currentThread().getName());

        Instant since = claim.previousSyncedAt() == null
                ? firstHistoryMonth(startedAt).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant()
                : claim.previousSyncedAt().minus(OVERLAP);

        try {
            String pgn = lichessClient.fetchGames(student.lichessUsername(), since);
            if (StringUtils.hasText(pgn)) {
                gameService.importFromPlatform(student, GameSource.LICHESS, pgn);
            }
            stateStore.succeed(claim.syncId(), startedAt);
        } catch (RuntimeException e) {
            log.warn("Lichess sync failed for student {}", student.id(), e);
            stateStore.fail(claim.syncId(), describe(e, Platform.LICHESS));
        }
    }

    public void syncChessCom(StudentResponse student) {
        if (student.chessComUsername() == null) {
            return;
        }
        Instant startedAt = clock.instant();
        stateStore.tryStart(student.id(), Platform.CHESS_COM, startedAt)
                .ifPresent(claim -> runChessCom(student, claim, startedAt));
    }

    void runChessCom(StudentResponse student, SyncClaim claim, Instant startedAt) {
        YearMonth lastArchive = claim.lastArchive() == null
                ? null
                : YearMonth.parse(claim.lastArchive(), ARCHIVE_MONTH);

        YearMonth firstMonth = lastArchive != null
                ? lastArchive
                : firstHistoryMonth(startedAt);

        try {
            List<YearMonth> months = chessComClient.fetchArchives(student.chessComUsername()).stream()
                    .filter(month -> !month.isBefore(firstMonth))
                    .toList();

            for (YearMonth month : months) {
                String etag = month.equals(lastArchive) ? claim.etag() : null;
                MonthResult result = chessComClient.fetchMonth(student.chessComUsername(), month, etag);

                if (result.notModified()) {
                    continue;
                }
                if (StringUtils.hasText(result.pgn())) {
                    gameService.importFromPlatform(student, GameSource.CHESS_COM, result.pgn());
                }
                stateStore.recordArchive(claim.syncId(), ARCHIVE_MONTH.format(month), result.etag());
            }

            stateStore.succeed(claim.syncId(), startedAt);
        } catch (RuntimeException e) {
            log.warn("Chess.com sync failed for student {}", student.id(), e);
            stateStore.fail(claim.syncId(), describe(e, Platform.CHESS_COM));
        }
    }

    private String describe(RuntimeException e, Platform platform) {
        if (e instanceof PlatformAccountNotFoundException || e instanceof InvalidPgnException) {
            return e.getMessage();
        } else if (e instanceof HttpClientErrorException.TooManyRequests) {
            return platform.name() + " rate limit reached; will retry on the next sync";
        }
        return "Unexpected error while syncing";
    }

    private static YearMonth firstHistoryMonth(Instant startedAt) {
        return YearMonth.from(startedAt.atZone(ZoneOffset.UTC)).minusMonths(INITIAL_MONTHS - 1);
    }
}
