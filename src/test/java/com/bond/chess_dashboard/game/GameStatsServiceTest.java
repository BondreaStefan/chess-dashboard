package com.bond.chess_dashboard.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.quality.Strictness;

import com.bond.chess_dashboard.auth.dto.AuthenticatedCoach;
import com.bond.chess_dashboard.coach.Role;
import com.bond.chess_dashboard.common.exception.ResourceNotFoundException;
import com.bond.chess_dashboard.game.dto.RatingCategoryResponse;
import com.bond.chess_dashboard.game.dto.RatingPoint;
import com.bond.chess_dashboard.game.dto.StudentActivity;
import com.bond.chess_dashboard.game.dto.StudentStatsResponse;
import com.bond.chess_dashboard.student.StudentService;
import com.bond.chess_dashboard.student.dto.StudentResponse;

@ExtendWith(MockitoExtension.class)
class GameStatsServiceTest {

    private static final AuthenticatedCoach COACH = new AuthenticatedCoach(1L, "coach@example.com", Role.COACH);

    private static final Instant LAST_BLITZ = Instant.parse("2026-10-31T12:00:00Z");
    private static final Instant LAST_RAPID = Instant.parse("2026-09-01T18:00:00Z");
    private static final Duration CATEGORY_WINDOW = Duration.ofDays(183);

    private static RatingCategoryProjection category(Platform platform, TimeClass timeClass,
            long games, Instant lastPlayedAt) {
        RatingCategoryProjection category = mock(RatingCategoryProjection.class,
                withSettings().strictness(Strictness.LENIENT));
        when(category.getPlatform()).thenReturn(platform);
        when(category.getTimeClass()).thenReturn(timeClass);
        when(category.getGames()).thenReturn(games);
        when(category.getLastPlayedAt()).thenReturn(lastPlayedAt);
        return category;
    }

    private static RatingPointProjection point(Instant playedAt, int rating) {
        RatingPointProjection point = mock(RatingPointProjection.class,
                withSettings().strictness(Strictness.LENIENT));
        when(point.getPlayedAt()).thenReturn(playedAt);
        when(point.getRating()).thenReturn(rating);
        return point;
    }

    private static StudentResponse ownedStudent() {
        return new StudentResponse(1L, "Andrei", "Ionescu", "andrei@example.com",
                COACH.id(), null, null, null, null);
    }

    @Mock
    private GameStatsRepository gameStatsRepository;

    @Mock
    private StudentService studentService;

    @InjectMocks
    private GameStatsService gameStatsService;

    @Test
    void throwsWhenStudentDoesNotExist() {
        when(studentService.getStudentById(999L, COACH))
                .thenThrow(new ResourceNotFoundException("Student", 999L));

        assertThatThrownBy(() -> gameStatsService.getStatsByStudentId(999L, COACH))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Student");

        verify(gameStatsRepository, never()).findStatsByStudentId(any());
    }

    @Test
    void computesWinRates() {
        StudentStatsProjection projection = mock(StudentStatsProjection.class);
        when(projection.getTotal()).thenReturn(3L);
        when(projection.getWins()).thenReturn(2L);
        when(projection.getLosses()).thenReturn(1L);
        when(projection.getDraws()).thenReturn(0L);
        when(projection.getGamesAsWhite()).thenReturn(2L);
        when(projection.getWinsAsWhite()).thenReturn(2L);
        when(projection.getGamesAsBlack()).thenReturn(1L);
        when(projection.getWinsAsBlack()).thenReturn(0L);

        StudentResponse student = new StudentResponse(1L, "Ion", "Popescu",
                "ion@example.com", 1L, null, null, null, null);
        when(studentService.getStudentById(1L, COACH)).thenReturn(student);
        when(gameStatsRepository.findStatsByStudentId(1L)).thenReturn(projection);

        StudentStatsResponse response = gameStatsService.getStatsByStudentId(1L, COACH);

        assertThat(response.winRate()).isEqualTo(66.7);
        assertThat(response.winRateAsWhite()).isEqualTo(100.0);
        assertThat(response.winRateAsBlack()).isEqualTo(0.0);
    }

    @Test
    void returnsZeroRatesWhenNoGames() {
        StudentStatsProjection projection = mock(StudentStatsProjection.class);
        when(projection.getTotal()).thenReturn(0L);
        when(projection.getGamesAsWhite()).thenReturn(0L);
        when(projection.getGamesAsBlack()).thenReturn(0L);

        StudentResponse student = new StudentResponse(1L, "Ion", "Popescu",
                "ion@example.com", 1L, null, null, null, null);
        when(studentService.getStudentById(1L, COACH)).thenReturn(student);
        when(gameStatsRepository.findStatsByStudentId(1L)).thenReturn(projection);

        StudentStatsResponse response = gameStatsService.getStatsByStudentId(1L, COACH);

        assertThat(response.winRate()).isZero();
        assertThat(response.winRateAsWhite()).isZero();
        assertThat(response.winRateAsBlack()).isZero();
    }

    @Test
    void skipsQueryForEmptyStudentList() {
        Instant since = Instant.parse("2026-10-24T12:00:00Z");

        assertThat(gameStatsService.getActivity(List.of(), since, since)).isEmpty();
        assertThat(gameStatsService.getPlatformBreakdown(List.of(), since)).isEmpty();

        verifyNoInteractions(gameStatsRepository);
    }

    @Test
    void mapsActivityProjectionToRecord() {
        Instant since14 = Instant.parse("2026-10-24T12:00:00Z");
        Instant since7 = Instant.parse("2026-10-31T12:00:00Z");
        Instant lastPlayed = Instant.parse("2026-11-05T18:00:00Z");

        StudentActivityProjection projection = mock(StudentActivityProjection.class);
        when(projection.getStudentId()).thenReturn(3L);
        when(projection.getGamesLast14Days()).thenReturn(8L);
        when(projection.getGamesLast7Days()).thenReturn(2L);
        when(projection.getLastPlayedAt()).thenReturn(lastPlayed);

        when(gameStatsRepository.findActivity(
                List.of(3L),
                since14.atOffset(ZoneOffset.UTC),
                since7.atOffset(ZoneOffset.UTC)))
                .thenReturn(List.of(projection));

        List<StudentActivity> result = gameStatsService.getActivity(List.of(3L), since14, since7);

        assertThat(result).containsExactly(new StudentActivity(3L, 8L, 2L, lastPlayed));
    }

    @Test
    void passesEnumNamesToRatingHistoryQuery() {
        Instant since = Instant.parse("2026-08-09T12:00:00Z");
        when(gameStatsRepository.findRatingHistory(any(), any(), any(), any())).thenReturn(List.of());

        gameStatsService.getRatingHistory(3L, Platform.CHESS_COM, TimeClass.BLITZ, since);

        verify(gameStatsRepository).findRatingHistory(
                3L, "CHESS_COM", "BLITZ", since.atOffset(ZoneOffset.UTC));
    }

    @Test
    void rejectsRatingCategoriesForForeignStudent() {
        when(studentService.getStudentById(99L, COACH))
                .thenThrow(new ResourceNotFoundException("Student", 99L));

        assertThatThrownBy(() -> gameStatsService.getRatingCategories(99L, COACH))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(gameStatsRepository);
    }

    @Test
    void buildsRatingCategoryFromHistoryAnchoredAtLastGame() {
        RatingCategoryProjection blitz = category(Platform.CHESS_COM, TimeClass.BLITZ, 39, LAST_BLITZ);
        List<RatingPointProjection> history = List.of(
                point(LAST_BLITZ.minus(Duration.ofDays(30)), 1400),
                point(LAST_BLITZ, 1437));

        when(studentService.getStudentById(1L, COACH)).thenReturn(ownedStudent());
        when(gameStatsRepository.findRatingCategories(1L)).thenReturn(List.of(blitz));
        when(gameStatsRepository.findRatingHistory(1L, "CHESS_COM", "BLITZ",
                LAST_BLITZ.minus(CATEGORY_WINDOW).atOffset(ZoneOffset.UTC)))
                .thenReturn(history);

        List<RatingCategoryResponse> categories = gameStatsService.getRatingCategories(1L, COACH);

        assertThat(categories).singleElement().satisfies(c -> {
            assertThat(c.platform()).isEqualTo(Platform.CHESS_COM);
            assertThat(c.timeClass()).isEqualTo(TimeClass.BLITZ);
            assertThat(c.current()).isEqualTo(1437);
            assertThat(c.games()).isEqualTo(39);
            assertThat(c.lastPlayedAt()).isEqualTo(LAST_BLITZ);
            assertThat(c.history()).extracting(RatingPoint::rating).containsExactly(1400, 1437);
        });
    }

    @Test
    void omitsCategoryWithoutRatedGames() {
        RatingCategoryProjection blitz = category(Platform.CHESS_COM, TimeClass.BLITZ, 39, LAST_BLITZ);
        RatingCategoryProjection rapid = category(Platform.CHESS_COM, TimeClass.RAPID, 11, LAST_RAPID);
        List<RatingPointProjection> blitzHistory = List.of(point(LAST_BLITZ, 1437));

        when(studentService.getStudentById(1L, COACH)).thenReturn(ownedStudent());
        when(gameStatsRepository.findRatingCategories(1L)).thenReturn(List.of(blitz, rapid));
        when(gameStatsRepository.findRatingHistory(1L, "CHESS_COM", "BLITZ",
                LAST_BLITZ.minus(CATEGORY_WINDOW).atOffset(ZoneOffset.UTC)))
                .thenReturn(blitzHistory);
        when(gameStatsRepository.findRatingHistory(1L, "CHESS_COM", "RAPID",
                LAST_RAPID.minus(CATEGORY_WINDOW).atOffset(ZoneOffset.UTC)))
                .thenReturn(List.of());

        List<RatingCategoryResponse> categories = gameStatsService.getRatingCategories(1L, COACH);

        assertThat(categories)
                .extracting(RatingCategoryResponse::timeClass)
                .containsExactly(TimeClass.BLITZ);
    }
}
