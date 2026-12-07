package com.bond.chess_dashboard.sync;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.bond.chess_dashboard.game.Platform;

@Component
class SyncStateStore {

    private static final Duration STALE_AFTER = Duration.ofMinutes(30);

    private final PlatformSyncRepository repository;

    SyncStateStore(PlatformSyncRepository repository) {
        this.repository = repository;
    }

    @Transactional
    Optional<SyncClaim> tryStart(Long studentId, Platform platform, Instant now) {
        PlatformSync sync = repository.findByStudentIdAndPlatform(studentId, platform)
                .orElseGet(() -> repository.saveAndFlush(new PlatformSync(studentId, platform)));

        Instant previousSyncedAt = sync.getLastSyncedAt();

        int claimed = repository.claim(sync.getId(), now, now.minus(STALE_AFTER));

        if (claimed == 0) {
            return Optional.empty();
        }
        return Optional.of(new SyncClaim(sync.getId(), previousSyncedAt));
    }

    @Transactional
    void succeed(Long syncId, Instant startedAt) {
        PlatformSync sync = repository.findById(syncId).orElseThrow();
        sync.markSucceeded(startedAt);
    }

    @Transactional
    void fail(Long syncId, String error) {
        PlatformSync sync = repository.findById(syncId).orElseThrow();
        sync.markFailed(error);
    }
}
