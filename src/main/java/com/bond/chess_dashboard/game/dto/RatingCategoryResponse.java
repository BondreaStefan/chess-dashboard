package com.bond.chess_dashboard.game.dto;

import java.time.Instant;
import java.util.List;

import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.game.TimeClass;

public record RatingCategoryResponse(
    Platform platform,
        TimeClass timeClass,
        int current,
        long games,
        Instant lastPlayedAt,
        List<RatingPoint> history
    ) {}
