package com.bond.chess_dashboard.sync;

import java.time.Instant;
import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bond.chess_dashboard.game.Platform;

interface PlatformSyncRepository extends JpaRepository<PlatformSync, Long> {
    Optional<PlatformSync> findByStudentIdAndPlatform(Long studentId, Platform platform);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE PlatformSync s SET s.status = 'RUNNING', s.startedAt = :now
            WHERE s.id = :id
              AND (s.status <> 'RUNNING' OR s.startedAt < :staleBefore)
            """)
    int claim(@Param("id") Long id, @Param("now") Instant now, @Param("staleBefore") Instant staleBefore);

    List<PlatformSync> findByStudentIdOrderByPlatform(Long studentId);
}
