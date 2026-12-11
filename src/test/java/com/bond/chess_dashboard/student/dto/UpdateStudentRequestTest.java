package com.bond.chess_dashboard.student.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UpdateStudentRequestTest {

    @Test
    void blankUsernamesBecomeNull() {
        var request = new UpdateStudentRequest("Ana", "Pop", "", "   ");

        assertThat(request.lichessUsername()).isNull();
        assertThat(request.chessComUsername()).isNull();
    }

    @Test
    void usernamesAndNamesAreStripped() {
        var request = new UpdateStudentRequest("  Ana ", " Pop", " VipStef ", "\tstef\n");

        assertThat(request.firstName()).isEqualTo("Ana");
        assertThat(request.lastName()).isEqualTo("Pop");
        assertThat(request.lichessUsername()).isEqualTo("VipStef");
        assertThat(request.chessComUsername()).isEqualTo("stef");
    }

    @Test
    void nullValuesStayNull() {
        var request = new UpdateStudentRequest(null, null, null, null);

        assertThat(request.firstName()).isNull();
        assertThat(request.lichessUsername()).isNull();
    }
}
