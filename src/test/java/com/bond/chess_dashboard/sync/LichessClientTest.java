package com.bond.chess_dashboard.sync;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;


class LichessClientTest {

    private static final String PGN = """
            [Event "rated blitz game"]
            [Site "https://lichess.org/game/A8BsAdwB"]
            [White "VipStef"]
            [Black "lythrumlyur"]
            [Result "0-1"]

            1. e4 b6 0-1
            """;

    private MockRestServiceServer server;
    private LichessClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new LichessClient(builder);
    }

    @Test
    void requestsStandardGamesSinceGivenInstant() {
        Instant since = Instant.parse("2024-12-05T00:00:00Z");

        server.expect(requestTo(startsWith("https://lichess.org/api/games/user/VipStef")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("since", String.valueOf(since.toEpochMilli())))
                .andExpect(queryParam("perfType", "ultraBullet,bullet,blitz,rapid,classical,correspondence,standard"))
                .andExpect(queryParam("opening", "true"))
                .andExpect(header(HttpHeaders.ACCEPT, "application/x-chess-pgn"))
                .andExpect(header(HttpHeaders.USER_AGENT, containsString("chess-dashboard")))
                .andRespond(withSuccess(PGN, MediaType.valueOf("application/x-chess-pgn")));

        String result = client.fetchGames("VipStef", since);

        assertThat(result).isEqualTo(PGN);
        server.verify();
    }

    @Test
    void throwsWhenAccountDoesNotExist() {
        server.expect(requestTo(startsWith("https://lichess.org/api/games/user/ghost")))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.fetchGames("ghost", Instant.now()))
                .isInstanceOf(PlatformAccountNotFoundException.class)
                .hasMessageContaining("ghost");
    }
}
