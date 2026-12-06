package com.bond.chess_dashboard.sync;

import java.time.Instant;

import com.bond.chess_dashboard.game.Platform;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "platform_sync")
class PlatformSync {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 20)
    private Platform platform;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SyncStatus status;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Column(name = "last_archive", length = 7)
    private String lastArchive;

    @Column(name = "etag", length = 255)
    private String etag;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    protected PlatformSync() {

    }

    PlatformSync(Long studentId, Platform platform) {
        this.studentId = studentId;
        this.platform = platform;
        this.status = SyncStatus.IDLE;
    }

    public Long getId() {
        return id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public Platform getPlatform() {
        return platform;
    }

    public SyncStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getLastSyncedAt() {
        return lastSyncedAt;
    }

    public String getLastArchive() {
        return lastArchive;
    }

    public String getEtag() {
        return etag;
    }

    public String getLastError() {
        return lastError;
    }

    void markSucceeded(Instant startedAt) {
        this.status = SyncStatus.OK;
        this.lastSyncedAt = startedAt;
        this.lastError = null;
    }

    void markFailed(String error) {
        this.status = SyncStatus.FAILED;
        this.lastError = error;
    }

    void recordArchive(String month, String etag) {
        this.lastArchive = month;
        this.etag = etag;
    }

}
