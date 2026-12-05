package com.bond.chess_dashboard.sync;

import java.time.Instant;

import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.bond.chess_dashboard.game.Platform;

@Component 
class LichessClient {
    
   private static final String PERF_TYPES =
        "ultraBullet,bullet,blitz,rapid,classical,correspondence,standard";

   private final RestClient restClient;

   LichessClient(RestClient.Builder builder) {
       this.restClient = builder
            .baseUrl("https://lichess.org")
            .defaultHeader(HttpHeaders.USER_AGENT, "chess-dashboard (github.com/BondreaStefan/chess-dashboard)")
            .build();
   }

   String fetchGames(String username, Instant since) {
      return restClient.get()
            .uri(uriBuilder -> uriBuilder
                  .path("/api/games/user/{username}")
                  .queryParam("since", since.toEpochMilli())
                  .queryParam("tags", true)
                  .queryParam("perfType", PERF_TYPES)
                  .queryParam("clocks", false)
                  .queryParam("evals", false)
                  .queryParam("opening", true)
                  .queryParam("literate", false)
                  .build(username))
            .accept(MediaType.valueOf("application/x-chess-pgn"))
            .retrieve()
            .onStatus(status -> status.isSameCodeAs(HttpStatus.NOT_FOUND), (request, response) -> {
               throw new PlatformAccountNotFoundException(Platform.LICHESS, username);
            })
            .body(String.class);
   }
}
