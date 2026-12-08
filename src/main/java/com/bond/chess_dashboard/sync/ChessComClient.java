package com.bond.chess_dashboard.sync;

import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.bond.chess_dashboard.game.Platform;

@Component
class ChessComClient {

    private static final String STANDARD_RULES = "chess";

    private final RestClient restClient;

    ChessComClient(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("https://api.chess.com")
                .defaultHeader(HttpHeaders.USER_AGENT, "chess-dashboard (github.com/BondreaStefan/chess-dashboard)")
                .build();
    }

    List<YearMonth> fetchArchives(String username) {
        ChessComArchives response = restClient.get()
                .uri("/pub/player/{username}/games/archives", normalize(username))
                .retrieve()
                .onStatus(status -> status.isSameCodeAs(HttpStatus.NOT_FOUND), (request, resp) -> {
                    throw new PlatformAccountNotFoundException(Platform.CHESS_COM, username);
                })
                .body(ChessComArchives.class);

        if (response == null || response.archives() == null) {
            return List.of();
        }
        return response.archives().stream()
                .map(ChessComClient::toYearMonth)
                .sorted()
                .toList();
    }

    MonthResult fetchMonth(String username, YearMonth month, String etag) {
        ResponseEntity<ChessComMonth> response = restClient.get()
                .uri("/pub/player/{username}/games/{year}/{month}",
                        normalize(username), month.getYear(), "%02d".formatted(month.getMonthValue()))
                .headers(headers -> {
                    if (etag != null) {
                        headers.setIfNoneMatch(etag);
                    }
                })
                .retrieve()
                .toEntity(ChessComMonth.class);

        if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_MODIFIED)) {
            return MonthResult.unchanged();
        }

        List<ChessComGame> games = response.getBody() == null || response.getBody().games() == null
                ? List.of()
                : response.getBody().games();

        String pgn = games.stream()
                .filter(game -> STANDARD_RULES.equals(game.rules()))
                .map(ChessComGame::pgn)
                .collect(Collectors.joining("\n\n"));

        return MonthResult.changed(pgn, response.getHeaders().getETag());
    }

    private static String normalize(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    private static YearMonth toYearMonth(String archiveUrl) {
        String[] parts = archiveUrl.split("/");
        return YearMonth.of(
                Integer.parseInt(parts[parts.length - 2]),
                Integer.parseInt(parts[parts.length - 1]));
    }
}
