package com.bond.chess_dashboard.student;

import com.bond.chess_dashboard.student.dto.StudentResponse;

public record StudentAccountsChanged(
    StudentResponse studentResponse,
    boolean lichessChanged,
    boolean chessComChanged
) {}
