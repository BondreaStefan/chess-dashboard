package com.bond.chess_dashboard.game;

import java.time.Instant;

interface RatingCategoryProjection {
    Platform getPlatform();
    TimeClass getTimeClass();
    long getGames();
    Instant getLastPlayedAt();
}
