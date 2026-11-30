package com.bond.chess_dashboard.game;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.Set;

interface GameRepository extends JpaRepository<Game, Long> {

    boolean existsBySourceAndExternalId(GameSource source, String externalId);

    Page<Game> findByStudentId(Long studentId, Pageable pageable);

    boolean existsByStudentIdAndFingerprint(Long studentId, String fingerprint);

    @Query("""
            SELECT g.fingerprint FROM Game g
            WHERE g.studentId = :studentId
              AND g.fingerprint IN :fingerprints
            """)
    Set<String> findExistingFingerprints(@Param("studentId") Long studentId,
            @Param("fingerprints") Collection<String> fingerprints);

}
