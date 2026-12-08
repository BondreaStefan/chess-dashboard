package com.bond.chess_dashboard.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ChessComClientTest {

    private static final String BASE = "https://api.chess.com/pub/player/s-bondrea/games";
    private static final String ETAG = "W/\"28d90b7ceb700de2883243a88233cb2d\"";

    private MockRestServiceServer server;
    private ChessComClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ChessComClient(builder);
    }

    // --- fetchArchives ---

    @Test
    void returnsArchiveMonthsSorted() {
        server.expect(requestTo(BASE + "/archives"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"archives": [
                          "https://api.chess.com/pub/player/s-bondrea/games/2026/11",
                          "https://api.chess.com/pub/player/s-bondrea/games/2024/07"
                        ]}
                        """, MediaType.APPLICATION_JSON));

        List<YearMonth> months = client.fetchArchives("S-Bondrea");

        assertThat(months).containsExactly(YearMonth.of(2024, 7), YearMonth.of(2026, 11));
        server.verify();
    }

    @Test
    void throwsWhenAccountDoesNotExist() {
        server.expect(requestTo("https://api.chess.com/pub/player/ghost/games/archives"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.fetchArchives("ghost"))
                .isInstanceOf(PlatformAccountNotFoundException.class)
                .hasMessageContaining("ghost");
    }

    // --- fetchMonth ---

    @Test
    void keepsOnlyStandardGamesAndReturnsEtag() {
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.setETag(ETAG);

        server.expect(requestTo(BASE + "/2026/07"))
                .andExpect(headerDoesNotExist(HttpHeaders.IF_NONE_MATCH))
                .andRespond(withSuccess("""
                        {"games": [
                          {"rules": "chess",    "pgn": "PGN-STANDARD-1"},
                          {"rules": "chess960", "pgn": "PGN-960"},
                          {"rules": "chess",    "pgn": "PGN-STANDARD-2"}
                        ]}
                        """, MediaType.APPLICATION_JSON).headers(responseHeaders));

        MonthResult result = client.fetchMonth("S-Bondrea", YearMonth.of(2026, 7), null);

        assertThat(result.notModified()).isFalse();
        assertThat(result.pgn()).isEqualTo("PGN-STANDARD-1\n\nPGN-STANDARD-2");
        assertThat(result.etag()).isEqualTo(ETAG);
        server.verify();
    }

    @Test
    void sendsEtagAndReportsUnchangedMonth() {
        server.expect(requestTo(BASE + "/2026/12"))
                .andExpect(header(HttpHeaders.IF_NONE_MATCH, ETAG))
                .andRespond(withStatus(HttpStatus.NOT_MODIFIED));

        MonthResult result = client.fetchMonth("S-Bondrea", YearMonth.of(2026, 12), ETAG);

        assertThat(result.notModified()).isTrue();
        server.verify();
    }

    @Test
    void returnsEmptyPgnForMonthWithoutStandardGames() {
        server.expect(requestTo(BASE + "/2026/03"))
                .andRespond(withSuccess("""
                        {"games": [ {"rules": "bughouse", "pgn": "PGN-BUGHOUSE"} ]}
                        """, MediaType.APPLICATION_JSON));

        MonthResult result = client.fetchMonth("S-Bondrea", YearMonth.of(2026, 3), null);

        assertThat(result.notModified()).isFalse();
        assertThat(result.pgn()).isEmpty();
    }
}
