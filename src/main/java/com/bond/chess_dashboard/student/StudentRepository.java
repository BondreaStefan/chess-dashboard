package com.bond.chess_dashboard.student;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface StudentRepository extends JpaRepository<Student, Long> {
    
    boolean existsByEmail(String email);

    boolean existsByLichessUsername(String lichessUsername);

    boolean existsByChessComUsername(String chessComUsername);

    List<Student> findByCoachId(Long coachId);
    
    Optional<Student> findByIdAndCoachId(Long id, Long coachId);

    List<Student> findByLichessUsernameIsNotNullOrChessComUsernameIsNotNull();
    
}
