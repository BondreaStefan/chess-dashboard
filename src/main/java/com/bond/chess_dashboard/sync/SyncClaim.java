package com.bond.chess_dashboard.sync;

import java.time.Instant;

record SyncClaim(Long syncId, Instant previousSyncedAt, String lastArchive, String etag) {}
