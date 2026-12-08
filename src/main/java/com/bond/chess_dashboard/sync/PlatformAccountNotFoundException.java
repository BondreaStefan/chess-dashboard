package com.bond.chess_dashboard.sync;

import com.bond.chess_dashboard.game.Platform;

class PlatformAccountNotFoundException extends RuntimeException {

    PlatformAccountNotFoundException(Platform platform, String username) {
        super("%s account '%s' not found".formatted(platform, username));
    }
}
