package com.bond.chess_dashboard.game;

import com.github.bhlangonijr.chesslib.pgn.PgnIterator;
import com.bond.chess_dashboard.common.exception.InvalidPgnException;
import com.github.bhlangonijr.chesslib.game.Game;
import com.github.bhlangonijr.chesslib.game.TimeControl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

class PgnParser {

    private static final DateTimeFormatter PGN_DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final DateTimeFormatter PGN_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_GAMES_PER_IMPORT = 1000;

    static ParsedGame parse(String pgn) {
        List<Game> games = load(pgn);
        if (games.isEmpty()) {
            throw new InvalidPgnException("No game found in PGN");
        }

        if (games.size() > 1) {
            throw new InvalidPgnException("PGN contains multiple games; use batch endpoint instead");
        }
        Game game = games.getFirst();

        return extract(game);
    }

    static List<ParsedGame> parseAll(String pgn) {
        List<Game> games = load(pgn);
        if (games.isEmpty()) {
            throw new InvalidPgnException("No game found in PGN");
        }

        if (games.size() > MAX_GAMES_PER_IMPORT) {
            throw new InvalidPgnException(
                    "PGN contains too many games (maximum " + MAX_GAMES_PER_IMPORT + "). "
                            + "Export a shorter date range.");
        }

        return games.stream().map(PgnParser::extract).toList();
    }

    private static ParsedGame extract(Game game) {
        if (game.getHalfMoves() == null || game.getHalfMoves().isEmpty()) {
            throw new InvalidPgnException("PGN doesn't contain any moves");
        }

        String result = game.getResult().getDescription();

        String whiteName = game.getWhitePlayer().getName();

        String blackName = game.getBlackPlayer().getName();

        Integer whiteElo = game.getWhitePlayer().getElo() > 0
                ? game.getWhitePlayer().getElo()
                : null;

        Integer blackElo = game.getBlackPlayer().getElo() > 0
                ? game.getBlackPlayer().getElo()
                : null;

        OffsetDateTime playedAt = parsePlayedAt(game);

        String ecoCode = game.getEco();

        String timeControl = extractTimeControl(game);

        int moveCount = moveCount(game);

        String pgn = game.toPgn(true, true);

        Platform platform = detectPlatform(game);

        TimeClass timeClass = TimeClass.from(timeControl, platform);

        String moves = game.getHalfMoves().toString();

        String fingerprint = fingerprint(whiteName, blackName, playedAt, moves);

        return new ParsedGame(result, whiteName, blackName, whiteElo, blackElo,
                playedAt, ecoCode, timeControl, moveCount, pgn, platform, timeClass, fingerprint);
    }

    private static OffsetDateTime parsePlayedAt(Game game) {
        LocalDate date;
        try {
            date = LocalDate.parse(game.getRound().getEvent().getStartDate(), PGN_DATE);
        } catch (Exception e) {
            return null;
        }

        LocalTime time = LocalTime.MIDNIGHT;
        Map<String, String> props = game.getProperty();
        if (props != null) {
            // Lichess: UTCTime; chess.com: EndTime ("16:37:47 GMT+0000")
            String raw = props.getOrDefault("UTCTime", props.get("EndTime"));
            if (raw != null) {
                try {
                    time = LocalTime.parse(raw.split(" ")[0], PGN_TIME);
                } catch (Exception e) {
                    // midnight is fine if we can't parse the time
                }
            }
        }
        return date.atTime(time).atOffset(ZoneOffset.UTC);
    }

    private static String extractTimeControl(Game game) {
        TimeControl tc = game.getRound().getEvent().getTimeControl();
        if (tc == null)
            return null;

        String value = tc.toPGNString();

        if ("?".equals(value)) {
            return null; // chesslib maps both "-" and "?" to "?"
        }

        // chesslib doesn't add the increment when it's 0 : "300" when it should be
        // "300+0"
        return value.matches("\\d+") ? value + "+0" : value;
    }

    private static int moveCount(Game game) {
        return (game.getHalfMoves().size() + 1) / 2;
    }

    private static List<Game> load(String pgn) {
        List<Game> games = new ArrayList<>();
        try (PgnIterator pgnIterator = new PgnIterator(pgn.lines().toList())) {
            for (Game game : pgnIterator) {
                games.add(game);
            }
        } catch (Exception e) {
            Throwable root = e;
            while (root.getCause() != null) {
                root = root.getCause();
            }
            throw new InvalidPgnException("Failed to parse PGN: " + root.getMessage(), e);
        }
        return games;
    }

    private static Platform detectPlatform(Game game) {
        String site = game.getRound().getEvent().getSite();
        Map<String, String> props = game.getProperty();
        String link = props != null ? props.get("Link") : null;

        if (containsIgnoreCase(site, "chess.com") || containsIgnoreCase(link, "chess.com")) {
            return Platform.CHESS_COM;
        }

        if (containsIgnoreCase(site, "lichess.org")) {
            return Platform.LICHESS;
        }

        return Platform.OTHER;
    }

    private static boolean containsIgnoreCase(String value, String fragment) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(fragment);
    }

    private static String fingerprint(String white, String black, OffsetDateTime playedAt, String moves) {
        String canonical = String.join("|",
                normalize(white),
                normalize(black),
                playedAt != null ? playedAt.toLocalDate().toString() : "",
                moves);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }
}