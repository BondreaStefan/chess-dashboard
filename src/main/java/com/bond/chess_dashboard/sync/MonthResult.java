package com.bond.chess_dashboard.sync;

record MonthResult(boolean notModified, String pgn, String etag) {

    static MonthResult unchanged() {
        return new MonthResult(true, null, null);
    }

    static MonthResult changed(String pgn, String etag) {
        return new MonthResult(false, pgn, etag);
    }
}
