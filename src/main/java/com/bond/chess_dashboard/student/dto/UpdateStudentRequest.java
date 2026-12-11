package com.bond.chess_dashboard.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.bond.chess_dashboard.student.Usernames; 

public record UpdateStudentRequest(
    @NotBlank(message = "{firstName.required}")
    @Size(max = 100, message = "{name.tooLong}")
    String firstName,

    @NotBlank(message = "{lastName.required}")
    @Size(max = 100, message = "{name.tooLong}")
    String lastName,

    @Size(max = 100, message = "{username.tooLong}")
    String lichessUsername,

    @Size(max = 100, message = "{username.tooLong}")
    String chessComUsername
) {
    public UpdateStudentRequest {
        firstName = firstName == null ? null : firstName.strip();
        lastName = lastName == null ? null : lastName.strip();
        lichessUsername = Usernames.normalize(lichessUsername);
        chessComUsername = Usernames.normalize(chessComUsername);
    }
}