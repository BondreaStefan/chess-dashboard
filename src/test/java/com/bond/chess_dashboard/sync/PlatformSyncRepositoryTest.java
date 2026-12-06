package com.bond.chess_dashboard.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import com.bond.chess_dashboard.game.Platform;
import com.bond.chess_dashboard.TestcontainersConfiguration;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class PlatformSyncRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final Instant STALE_BEFORE = NOW.minus(Duration.ofMinutes(30));

    @Autowired
    private PlatformSyncRepository repository;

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

    private PlatformSync savedSync(String email, Platform platform) {
        return repository.saveAndFlush(new PlatformSync(insertStudent(email), platform));
    }

    @Test
    void claimsIdleSync() {
        PlatformSync sync = savedSync("a@example.com", Platform.LICHESS);

        int claimed = repository.claim(sync.getId(), NOW, STALE_BEFORE);

        assertThat(claimed).isEqualTo(1);
        PlatformSync reloaded = repository.findById(sync.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(SyncStatus.RUNNING);
        assertThat(reloaded.getStartedAt()).isEqualTo(NOW);
    }

    @Test
    void refusesSecondClaimWhileRunning() {
        PlatformSync sync = savedSync("a@example.com", Platform.LICHESS);

        int first = repository.claim(sync.getId(), NOW, STALE_BEFORE);
        int second = repository.claim(sync.getId(), NOW.plusSeconds(5), STALE_BEFORE.plusSeconds(5));

        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
    }

    @Test
    void reclaimsAbandonedRunningSync() {
        PlatformSync sync = savedSync("a@example.com", Platform.LICHESS);
        Instant crashedAt = NOW.minus(Duration.ofHours(2));
        repository.claim(sync.getId(), crashedAt, crashedAt.minus(Duration.ofMinutes(30)));

        int claimed = repository.claim(sync.getId(), NOW, STALE_BEFORE);

        assertThat(claimed).isEqualTo(1);
        assertThat(repository.findById(sync.getId()).orElseThrow().getStartedAt()).isEqualTo(NOW);
    }

    @Test
    void reclaimsAfterSuccessfulSync() {
        PlatformSync sync = savedSync("a@example.com", Platform.LICHESS);
        repository.claim(sync.getId(), NOW.minus(Duration.ofDays(1)), STALE_BEFORE.minus(Duration.ofDays(1)));

        PlatformSync running = repository.findById(sync.getId()).orElseThrow();
        running.markSucceeded(running.getStartedAt());
        repository.saveAndFlush(running);

        assertThat(repository.claim(sync.getId(), NOW, STALE_BEFORE)).isEqualTo(1);
    }

    @Test
    void allowsOneRowPerPlatformForSameStudent() {
        Long student = insertStudent("a@example.com");

        repository.saveAndFlush(new PlatformSync(student, Platform.LICHESS));
        repository.saveAndFlush(new PlatformSync(student, Platform.CHESS_COM));

        assertThat(repository.findByStudentIdAndPlatform(student, Platform.LICHESS)).isPresent();
        assertThat(repository.findByStudentIdAndPlatform(student, Platform.CHESS_COM)).isPresent();
    }

    @Test
    void rejectsSecondRowForSameStudentAndPlatform() {
        Long student = insertStudent("a@example.com");
        repository.saveAndFlush(new PlatformSync(student, Platform.LICHESS));

        assertThatThrownBy(() -> repository.saveAndFlush(new PlatformSync(student, Platform.LICHESS)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
