package com.bond.chess_dashboard.sync;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.bond.chess_dashboard.student.StudentService;
import com.bond.chess_dashboard.student.dto.StudentResponse;

@Component
class DailySyncJob {

    private static final Logger log = LoggerFactory.getLogger(DailySyncJob.class);

    private final StudentService studentService;
    private final SyncService syncService;

    DailySyncJob(StudentService studentService, SyncService syncService) {
        this.studentService = studentService;
        this.syncService = syncService;
    }

    @Scheduled(cron = "${sync.daily-cron}", zone = "Europe/Bucharest")
    void runDailySync() {
        List<StudentResponse> students = studentService.getStudentsWithOnlineAccounts();
        log.info("Daily sync started for {} students", students.size());

        for (StudentResponse student : students) {
            try {
                syncService.syncLichess(student);
                syncService.syncChessCom(student);
            } catch (RuntimeException e) {
                log.warn("Daily sync failed for student {}", student.id(), e);
            }
        }

        log.info("Daily sync finished");
    }
}
