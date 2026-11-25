package com.bond.chess_dashboard.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.bond.chess_dashboard.TestcontainersConfiguration;


@DataJpaTest
@Import(TestcontainersConfiguration.class)
class GameRepositoryTest {

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long insertStudent(String email) {
        return ((Number) entityManager.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO student (first_name, last_name, email)
                        VALUES ('Test', 'Student', :email)
                        RETURNING id
                        """)
                .setParameter("email", email)
                .getSingleResult()).longValue();
    }

    private Game gameWithFingerprint(Long studentId, String fingerprint) {
        Game game = new Game(studentId, GameSource.MANUAL, "pgn", Color.WHITE, GameResult.WIN);
        game.applyMetadata(new ParsedGame(
                "1-0", "White", "Black", 1500, 1500,
                OffsetDateTime.parse("2026-11-01T12:00:00Z"),
                null, "180+0", 20, "pgn",
                Platform.CHESS_COM, TimeClass.BLITZ, fingerprint));
        return game;
    }

    @Test
    void rejectsSameFingerprintForSameStudent() {
        Long student = insertStudent("a@example.com");
        gameRepository.saveAndFlush(gameWithFingerprint(student, "abc"));

        assertThatThrownBy(() -> gameRepository.saveAndFlush(gameWithFingerprint(student, "abc")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsSameFingerprintForDifferentStudents() {
        Long first = insertStudent("a@example.com");
        Long second = insertStudent("b@example.com");

        gameRepository.saveAndFlush(gameWithFingerprint(first, "abc"));
        gameRepository.saveAndFlush(gameWithFingerprint(second, "abc"));

        assertThat(gameRepository.count()).isEqualTo(2);
    }

    @Test
    void allowsMultipleGamesWithoutFingerprint() {
        Long student = insertStudent("a@example.com");

        gameRepository.saveAndFlush(gameWithFingerprint(student, null));
        gameRepository.saveAndFlush(gameWithFingerprint(student, null));

        assertThat(gameRepository.count()).isEqualTo(2);
    }
}
