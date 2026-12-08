package com.bond.chess_dashboard.sync;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bond.chess_dashboard.auth.dto.AuthenticatedCoach;
import com.bond.chess_dashboard.student.StudentService;
import com.bond.chess_dashboard.student.dto.StudentResponse;
import com.bond.chess_dashboard.sync.dto.SyncStatusResponse;

@RestController
@RequestMapping("/api/v1/students/{id}/sync")
public class SyncController {

    private final StudentService studentService;
    private final SyncCoordinator syncCoordinator;
    private final SyncStateStore stateStore;

    SyncController(StudentService studentService,
                   SyncCoordinator syncCoordinator,
                   SyncStateStore stateStore) {
        this.studentService = studentService;
        this.syncCoordinator = syncCoordinator;
        this.stateStore = stateStore;
    }

    @PostMapping
    public ResponseEntity<List<SyncStatusResponse>> sync(@PathVariable Long id,
                                                        @AuthenticationPrincipal AuthenticatedCoach coach) {
        StudentResponse student = studentService.getStudentById(id, coach);
        syncCoordinator.requestSync(student);
        return ResponseEntity.accepted().body(stateStore.getStatuses(student.id()));
    }

    @GetMapping
    public ResponseEntity<List<SyncStatusResponse>> status(@PathVariable Long id,
                                                          @AuthenticationPrincipal AuthenticatedCoach coach) {
        StudentResponse student = studentService.getStudentById(id, coach);
        return ResponseEntity.ok(stateStore.getStatuses(student.id()));
    }
}
