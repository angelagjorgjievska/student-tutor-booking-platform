package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.*;
import mk.ukim.finki.tutorapp.model.dto.BookingIssueResponse;
import mk.ukim.finki.tutorapp.model.dto.ResolveBookingIssueRequest;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.repository.BookingHistoryRepository;
import mk.ukim.finki.tutorapp.repository.BookingIssueRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.PaymentRepository;
import mk.ukim.finki.tutorapp.service.EmailNotificationService;
import mk.ukim.finki.tutorapp.service.ReviewService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BookingIssueServiceImplTest {
    @Mock private BookingRepository bookingRepository;
    @Mock private BookingIssueRepository issueRepository;
    @Mock private BookingHistoryRepository historyRepository;
    @Mock private EmailNotificationService emailService;
    @Mock private ReviewService reviewService;
    @Mock private PaymentRepository paymentRepository;
    @InjectMocks private BookingIssueServiceImpl service;

    @Test
    void reportedIssuesKeepPaginationAndOriginalSlotDetails() {
        User admin = User.builder().role(Role.ADMIN).build();
        User student = User.builder().name("Ana").surname("Jones").build();
        User tutorUser = User.builder().name("Henry").surname("Johnson").build();
        TutorProfile tutor = new TutorProfile();
        tutor.setUser(tutorUser);
        Subject subject = new Subject();
        subject.setName("English");
        AvailabilitySlot originalSlot = new AvailabilitySlot();
        originalSlot.setId(7L);
        originalSlot.setStartTime(LocalDateTime.of(2026, 11, 12, 10, 0));
        originalSlot.setEndTime(originalSlot.getStartTime().plusHours(1));
        AvailabilitySlot currentSlot = new AvailabilitySlot();
        currentSlot.setId(8L);
        Booking booking = Booking.builder().id(5L).student(student).tutor(tutor)
                .subject(subject).slot(currentSlot).status(BookingStatus.BOOKED).build();
        BookingIssue issue = BookingIssue.builder().id(2L).booking(booking).slot(originalSlot)
                .issueType(BookingIssueType.OTHER).status(BookingIssueStatus.OPEN).build();
        PageRequest pageable = PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "id"));
        when(issueRepository.findReportedIssuesByStatus(BookingIssueStatus.OPEN, pageable))
                .thenReturn(new PageImpl<>(List.of(issue), pageable, 3));

        var result = service.getReportedIssues(admin, BookingIssueStatus.OPEN, 1, 2);

        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getPage()).isEqualTo(1);
        BookingIssueResponse response = result.getContent().get(0);
        assertThat(response.getStudentName()).isEqualTo("Ana Jones");
        assertThat(response.getTutorName()).isEqualTo("Henry Johnson");
        assertThat(response.getSubjectName()).isEqualTo("English");
        assertThat(response.getSlotId()).isEqualTo(7L);
        assertThat(response.isCurrentSlot()).isFalse();
        assertThat(response.getIssueResolvedByName()).isNull();
    }

    @Test
    void correctingCompletedLessonRefreshesRatingAndRecordsHistory() {
        User admin = User.builder().id(1L).role(Role.ADMIN).build();
        User student = User.builder().id(2L).name("Ana").build();
        TutorProfile tutor = new TutorProfile();
        tutor.setId(3L);
        tutor.setUser(User.builder().name("Henry").build());
        Subject subject = new Subject();
        subject.setName("English");
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(7L);
        slot.setStartTime(LocalDateTime.now().minusDays(1));
        slot.setEndTime(slot.getStartTime().plusHours(1));
        Booking booking = Booking.builder().id(5L).student(student).tutor(tutor)
                .subject(subject).slot(slot).status(BookingStatus.COMPLETED).build();
        BookingIssue issue = BookingIssue.builder().id(9L).booking(booking).slot(slot)
                .status(BookingIssueStatus.OPEN).issueType(BookingIssueType.OTHER).build();
        when(issueRepository.findBookingIdForIssue(9L)).thenReturn(Optional.of(5L));
        when(bookingRepository.findWithLockingById(5L)).thenReturn(Optional.of(booking));
        when(issueRepository.findById(9L)).thenReturn(Optional.of(issue));
        when(issueRepository.save(issue)).thenReturn(issue);
        ResolveBookingIssueRequest request = new ResolveBookingIssueRequest();
        request.setResolution("The lesson did not take place");
        request.setCorrectedStatus(BookingStatus.NOT_HELD);
        request.setNotHeldReason(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);

        service.resolveReportedIssue(admin, 9L, request);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.NOT_HELD);
        assertThat(booking.getNotHeldReason()).isEqualTo(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);
        verify(reviewService).refreshTutorRating(tutor);
        ArgumentCaptor<BookingHistory> history = ArgumentCaptor.forClass(BookingHistory.class);
        verify(historyRepository, org.mockito.Mockito.times(2)).save(history.capture());
        assertThat(history.getAllValues()).extracting(BookingHistory::getAction)
                .contains(BookingHistoryAction.OUTCOME_CORRECTED, BookingHistoryAction.ISSUE_RESOLVED);
        assertThat(history.getAllValues().get(0).getPreviousStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(history.getAllValues().get(0).getNewStatus()).isEqualTo(BookingStatus.NOT_HELD);
    }

    @Test
    void refundedLessonOutcomeCannotBeCorrected() {
        User admin = User.builder().id(1L).role(Role.ADMIN).build();
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(7L);
        slot.setEndTime(LocalDateTime.now().minusDays(1));
        Booking booking = Booking.builder().id(5L).slot(slot).status(BookingStatus.NOT_HELD).build();
        BookingIssue issue = BookingIssue.builder().id(9L).booking(booking).slot(slot)
                .status(BookingIssueStatus.OPEN).build();
        Payment payment = new Payment();
        payment.setStatus(PaymentStatus.REFUNDED);
        when(issueRepository.findBookingIdForIssue(9L)).thenReturn(Optional.of(5L));
        when(bookingRepository.findWithLockingById(5L)).thenReturn(Optional.of(booking));
        when(issueRepository.findById(9L)).thenReturn(Optional.of(issue));
        when(paymentRepository.findByBooking_Id(5L)).thenReturn(Optional.of(payment));
        ResolveBookingIssueRequest request = new ResolveBookingIssueRequest();
        request.setResolution("Correct the outcome");
        request.setCorrectedStatus(BookingStatus.COMPLETED);

        assertThatThrownBy(() -> service.resolveReportedIssue(admin, 9L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("The outcome of a refunded lesson cannot be changed");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.NOT_HELD);
        assertThat(issue.getStatus()).isEqualTo(BookingIssueStatus.OPEN);
        verify(bookingRepository, never()).save(booking);
        verify(reviewService, never()).refreshTutorRating(org.mockito.ArgumentMatchers.any());
    }
}
