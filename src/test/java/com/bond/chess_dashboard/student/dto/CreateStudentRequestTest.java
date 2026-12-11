package com.bond.chess_dashboard.student.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CreateStudentRequestTest {

    @Test
    void blankUsernamesBecomeNull() {
        var request = new CreateStudentRequest("Ana", "Pop","ana.pop@example.com" , "", "   ");

        assertThat(request.lichessUsername()).isNull();
        assertThat(request.chessComUsername()).isNull();
    }

    @Test
    void usernamesAndNamesAreStripped() {
        var request = new CreateStudentRequest("  Ana ", " Pop", "ana.pop@example.com" ," VipStef ", "\tstef\n");

        assertThat(request.firstName()).isEqualTo("Ana");
        assertThat(request.lastName()).isEqualTo("Pop");
        assertThat(request.lichessUsername()).isEqualTo("VipStef");
        assertThat(request.chessComUsername()).isEqualTo("stef");
    }

    @Test
    void nullValuesStayNull() {
        var request = new CreateStudentRequest(null, null,"ana.pop@example.com" , null, null);

        assertThat(request.firstName()).isNull();
        assertThat(request.lichessUsername()).isNull();
    }
}

