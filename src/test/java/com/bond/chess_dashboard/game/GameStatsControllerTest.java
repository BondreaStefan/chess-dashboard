package com.bond.chess_dashboard.game;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.bond.chess_dashboard.auth.JwtService;
import com.bond.chess_dashboard.auth.dto.AuthenticatedCoach;
import com.bond.chess_dashboard.game.dto.RatingCategoryResponse;
import com.bond.chess_dashboard.game.dto.RatingPoint;
import com.bond.chess_dashboard.coach.Role;
import com.bond.chess_dashboard.common.exception.ResourceNotFoundException;
import com.bond.chess_dashboard.common.config.SecurityConfig;

@WebMvcTest(GameStatsController.class)
@Import(SecurityConfig.class)
class GameStatsControllerTest {

    private static final AuthenticatedCoach COACH = new AuthenticatedCoach(1L, "coach@example.com", Role.COACH);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GameStatsService gameStatsService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void returnsRatingCategoriesForStudent() throws Exception {
        Instant lastPlayed = Instant.parse("2026-10-31T12:00:00Z");
        RatingCategoryResponse blitz = new RatingCategoryResponse(
                Platform.CHESS_COM, TimeClass.BLITZ, 1437, 39, lastPlayed,
                List.of(new RatingPoint(lastPlayed, 1437)));

        when(gameStatsService.getRatingCategories(1L, COACH)).thenReturn(List.of(blitz));

        mockMvc.perform(get("/api/v1/stats/ratings").param("studentId", "1").with(asCoach()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].platform").value("CHESS_COM"))
                .andExpect(jsonPath("$[0].timeClass").value("BLITZ"))
                .andExpect(jsonPath("$[0].current").value(1437))
                .andExpect(jsonPath("$[0].history[0].rating").value(1437));
    }

    @Test
    void returns404ForForeignStudentRatings() throws Exception {
        when(gameStatsService.getRatingCategories(9L, COACH))
                .thenThrow(new ResourceNotFoundException("Student", 9L));

        mockMvc.perform(get("/api/v1/stats/ratings").param("studentId", "9").with(asCoach()))
                .andExpect(status().isNotFound());
    }

    private static RequestPostProcessor asCoach() {
        return authentication(new UsernamePasswordAuthenticationToken(
                COACH, null, List.of(new SimpleGrantedAuthority("ROLE_COACH"))));
    }
}
