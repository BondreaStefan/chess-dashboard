package com.bond.chess_dashboard.sync.dto;

import java.time.Instant;

import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.sync.SyncStatus;

public record SyncStatusResponse(
    Platform platform,
    SyncStatus status,
    Instant lastSyncedAt,
    String lastError) {
}