package com.bond.chess_dashboard.student;

public final class Usernames {

    private Usernames() {
    }

    public static String normalize(String username) {
        if (username == null) {
            return null;
        }
        String stripped = username.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
