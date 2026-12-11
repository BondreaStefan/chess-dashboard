package com.bond.chess_dashboard.student;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.bond.chess_dashboard.auth.dto.AuthenticatedCoach;
import com.bond.chess_dashboard.coach.CoachService;
import com.bond.chess_dashboard.coach.Role;
import com.bond.chess_dashboard.common.exception.DuplicateResourceException;
import com.bond.chess_dashboard.common.exception.ResourceNotFoundException;
import com.bond.chess_dashboard.student.dto.CreateStudentRequest;
import com.bond.chess_dashboard.student.dto.StudentResponse;
import com.bond.chess_dashboard.student.dto.UpdateStudentRequest;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private CoachService coachService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private StudentService studentService;

    private static final AuthenticatedCoach COACH = new AuthenticatedCoach(1L, "coach@example.com", Role.COACH);

    private Student studentWithAccounts(String lichess, String chessCom) {
        Student student = new Student("Ion", "Popescu", "ion@example.com", 1L);
        student.setLichessUsername(lichess);
        student.setChessComUsername(chessCom);
        return student;
    }

    private StudentAccountsChanged capturedEvent() {
        ArgumentCaptor<StudentAccountsChanged> captor = ArgumentCaptor.forClass(StudentAccountsChanged.class);
        verify(eventPublisher).publishEvent(captor.capture());
        return captor.getValue();
    }

    @Test
    void allowsUpdateWhenLichessUsernameIsUnchanged() {
        Student existing = new Student("Andrei", "Ionescu", "andrei@example.com", 1L);
        existing.setLichessUsername("andrei_chess");

        UpdateStudentRequest request = new UpdateStudentRequest(
                "Andrei-Mihai", "Ionescu", "andrei_chess", null);

        when(studentRepository.findByIdAndCoachId(1L, 1L)).thenReturn(Optional.of(existing));

        StudentResponse response = studentService.updateStudent(1L, request, COACH);

        assertThat(response.firstName()).isEqualTo("Andrei-Mihai");
        assertThat(response.lichessUsername()).isEqualTo("andrei_chess");

        verify(studentRepository, never()).existsByLichessUsername(any());
    }

    @Test
    void throwsWhenUpdatingToExistingUsername() {
        Student secondStudent = new Student("Ion", "Popescu", "ion@example.com", 1L);
        secondStudent.setLichessUsername("ion_chess");

        UpdateStudentRequest request = new UpdateStudentRequest("Ion", "Popescu",
                "andrei_chess", null);

        when(studentRepository.findByIdAndCoachId(2L, 1L)).thenReturn(Optional.of(secondStudent));
        when(studentRepository.existsByLichessUsername("andrei_chess")).thenReturn(true);

        assertThatThrownBy(() -> studentService.updateStudent(2L, request, COACH))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("lichessUsername");

    }

    @Test
    void assignsCurrentCoachToNewStudent() {
        CreateStudentRequest request = new CreateStudentRequest("Ion", "Popescu",
                "ion@example.com", null, null);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentResponse response = studentService.createStudent(request, COACH);

        assertThat(response.coachId()).isEqualTo(1L);
        assertThat(response.firstName()).isEqualTo("Ion");
    }

    @Test
    void listsOnlyOwnStudentsForCoach() {
        when(studentRepository.findByCoachId(1L)).thenReturn(List.of());

        studentService.getStudents(COACH);

        verify(studentRepository).findByCoachId(1L);
        verify(studentRepository, never()).findAll();
    }

    @Test
    void listsAllStudentsForAdmin() {
        AuthenticatedCoach admin = new AuthenticatedCoach(9L, "admin@example.com", Role.ADMIN);
        when(studentRepository.findAll()).thenReturn(List.of());

        studentService.getStudents(admin);

        verify(studentRepository).findAll();
        verify(studentRepository, never()).findByCoachId(any());
    }

    @Test
    void doesNotFindStudentOfAnotherCoach() {
        when(studentRepository.findByIdAndCoachId(5L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.getStudentById(5L, COACH))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void adminFindsAnyStudent() {
        Student student = new Student("Ion", "Popescu", "ion@example.com", 7L);
        AuthenticatedCoach admin = new AuthenticatedCoach(9L, "admin@example.com", Role.ADMIN);
        when(studentRepository.findById(5L)).thenReturn(Optional.of(student));

        assertThat(studentService.getStudentById(5L, admin)).isNotNull();
        verify(studentRepository, never()).findByIdAndCoachId(any(), any());
    }

    @Test
    void publishesEventWhenLichessUsernameChanges() {
        when(studentRepository.findByIdAndCoachId(5L, 1L))
                .thenReturn(Optional.of(studentWithAccounts("OldName", "S-Bondrea")));

        studentService.updateStudent(5L,
                new UpdateStudentRequest("Ion", "Popescu", "NewName", "S-Bondrea"), COACH);

        StudentAccountsChanged event = capturedEvent();
        assertThat(event.lichessChanged()).isTrue();
        assertThat(event.chessComChanged()).isFalse();
        assertThat(event.studentResponse().lichessUsername()).isEqualTo("NewName");
    }

    @Test
    void publishesEventWhenUsernameIsRemoved() {
        when(studentRepository.findByIdAndCoachId(5L, 1L))
                .thenReturn(Optional.of(studentWithAccounts(null, "S-Bondrea")));

        studentService.updateStudent(5L,
                new UpdateStudentRequest("Ion", "Popescu", null, null), COACH);

        StudentAccountsChanged event = capturedEvent();
        assertThat(event.lichessChanged()).isFalse();
        assertThat(event.chessComChanged()).isTrue();
    }

    @Test
    void ignoresUsernameCaseChange() {
        when(studentRepository.findByIdAndCoachId(5L, 1L))
                .thenReturn(Optional.of(studentWithAccounts("vipstef", null)));

        studentService.updateStudent(5L,
                new UpdateStudentRequest("Ion", "Popescu", "VipStef", null), COACH);

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void publishesNothingWhenOnlyNameChanges() {
        when(studentRepository.findByIdAndCoachId(5L, 1L))
                .thenReturn(Optional.of(studentWithAccounts("VipStef", "S-Bondrea")));

        studentService.updateStudent(5L,
                new UpdateStudentRequest("Ionut", "Popescu", "VipStef", "S-Bondrea"), COACH);

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void publishesEventForNewStudentWithAccount() {
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        studentService.createStudent(
                new CreateStudentRequest("Ion", "Popescu", "ion@example.com", null, "S-Bondrea"), COACH);

        StudentAccountsChanged event = capturedEvent();
        assertThat(event.lichessChanged()).isFalse();
        assertThat(event.chessComChanged()).isTrue();
    }

    @Test
    void publishesNothingForNewStudentWithoutAccounts() {
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        studentService.createStudent(
                new CreateStudentRequest("Ion", "Popescu", "ion@example.com", null, null), COACH);

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void updateWithBlankUsernameForMissingAccountDoesNotTriggerSync() {
        Student student = studentWithAccounts("VipStef", null);
        when(studentRepository.findByIdAndCoachId(1L, COACH.id())).thenReturn(Optional.of(student));

        var request = new UpdateStudentRequest("Andrei", "Pop", "VipStef", "");

        StudentResponse response = studentService.updateStudent(1L, request, COACH);

        assertThat(response.firstName()).isEqualTo("Andrei");
        assertThat(student.getChessComUsername()).isNull();
        verify(studentRepository, never()).existsByLichessUsername(any());
        verify(studentRepository, never()).existsByChessComUsername(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void updateWithPaddedUnchangedUsernamesDoesNotTriggerSync() {
        Student student = studentWithAccounts("VipStef", "stef");
        when(studentRepository.findByIdAndCoachId(1L, COACH.id())).thenReturn(Optional.of(student));

        var request = new UpdateStudentRequest("Andrei", "Pop", "  VipStef ", " stef\t");

        studentService.updateStudent(1L, request, COACH);

        assertThat(student.getLichessUsername()).isEqualTo("VipStef");
        assertThat(student.getChessComUsername()).isEqualTo("stef");
        verify(studentRepository, never()).existsByLichessUsername(any());
        verify(studentRepository, never()).existsByChessComUsername(any());
        verifyNoInteractions(eventPublisher);
    }
}
