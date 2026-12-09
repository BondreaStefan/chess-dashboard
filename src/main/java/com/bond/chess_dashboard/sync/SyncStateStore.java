package com.bond.chess_dashboard.sync;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.sync.dto.SyncStatusResponse;

@Component
class SyncStateStore {

    private static final Duration STALE_AFTER = Duration.ofMinutes(30);

    private final PlatformSyncRepository repository;

    SyncStateStore(PlatformSyncRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    Optional<SyncClaim> tryStart(Long studentId, Platform platform, Instant now) {
        PlatformSync sync = repository.findByStudentIdAndPlatform(studentId, platform)
                .orElseGet(() -> repository.saveAndFlush(new PlatformSync(studentId, platform)));

        Instant previousSyncedAt = sync.getLastSyncedAt();
        String lastArchive = sync.getLastArchive();
        String etag = sync.getEtag();

        int claimed = repository.claim(sync.getId(), now, now.minus(STALE_AFTER));

        if (claimed == 0) {
            return Optional.empty();
        }
        return Optional.of(new SyncClaim(sync.getId(), previousSyncedAt, lastArchive, etag));
    }

    @Transactional(readOnly = true)
    List<SyncStatusResponse> getStatuses(Long studentId) {
        return repository.findByStudentIdOrderByPlatform(studentId).stream()
                .map(sync -> new SyncStatusResponse(
                        sync.getPlatform(), sync.getStatus(), sync.getLastSyncedAt(), sync.getLastError()))
                .toList();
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

    @Transactional
    void recordArchive(Long syncId, String month, String etag) {
        PlatformSync sync = repository.findById(syncId).orElseThrow();
        sync.recordArchive(month, etag);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void reset(Long studentId, Platform platform) {
        repository.findByStudentIdAndPlatform(studentId, platform)
                .ifPresent(repository::delete);
    }
}
