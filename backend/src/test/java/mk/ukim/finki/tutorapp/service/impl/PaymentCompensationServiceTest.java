package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.Payment;
import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.PaymentResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueType;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.PaymentRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentCompensationServiceTest {
    @Mock private PaymentRepository paymentRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private TutorSubjectRepository tutorSubjectRepository;
    @InjectMocks private PaymentServiceImpl service;

    private User student;
    private Booking booking;
    private Payment payment;

    @BeforeEach
    void setUp() {
        student = User.builder().id(8L).role(Role.STUDENT).build();
        User tutorUser = User.builder()
                .id(20L).name("Marko").surname("Markovski").role(Role.TUTOR).build();
        TutorProfile tutor = new TutorProfile();
        tutor.setId(1L);
        tutor.setUser(tutorUser);
        Subject subject = new Subject();
        subject.setName("Mathematics");
        booking = Booking.builder()
                .id(99L).student(student).tutor(tutor).subject(subject)
                .status(BookingStatus.NOT_HELD).build();
        payment = new Payment();
        payment.setId(10L);
        payment.setBooking(booking);
        payment.setAmount(new BigDecimal("25.00"));
        payment.setCurrency("USD");
        payment.setStatus(PaymentStatus.PAID);
        payment.setProviderReference("demo-existing-payment");
    }

    @Test
    void studentPaymentListKeepsCompensationAndTotals() {
        booking.setNotHeldReason(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);
        when(paymentRepository.findAllByBooking_Student_IdOrderByCreatedAtDesc(student.getId()))
                .thenReturn(List.of(payment));

        var result = service.getStudentPayments(student);

        assertThat(result.getTotalSpent()).isEqualByComparingTo("25.00");
        assertThat(result.getPayments()).singleElement().satisfies(row -> {
            assertThat(row.getSubjectName()).isEqualTo("Mathematics");
            assertThat(row.isCanRefund()).isTrue();
            assertThat(row.isCanReschedule()).isTrue();
        });
    }

    @Test
    void tutorPaymentPageKeepsStudentAndSubjectDetails() {
        PageRequest pageable = PageRequest.of(0, 10);
        when(paymentRepository.findTutorPayments(20L, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(payment), pageable, 1));

        var result = service.getTutorPayments(booking.getTutor().getUser(), null, null, 0, 10);

        assertThat(result.payments().getTotalElements()).isEqualTo(1);
        assertThat(result.payments().getContent()).singleElement().satisfies(row -> {
            assertThat(row.bookingId()).isEqualTo(99L);
            assertThat(row.subjectName()).isEqualTo("Mathematics");
        });
    }

    @ParameterizedTest
    @EnumSource(LessonNotHeldReason.class)
    void eligibleNotHeldReasonsGrantBothCompensationOptions(LessonNotHeldReason reason) {
        booking.setNotHeldReason(reason);
        stubPaymentRead();

        PaymentResponse response = service.getPaymentForBooking(student, booking.getId());

        boolean eligible = reason != LessonNotHeldReason.STUDENT_DID_NOT_ATTEND;
        assertThat(response.isCanRefund()).isEqualTo(eligible);
        assertThat(response.isCanReschedule()).isEqualTo(eligible);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(paymentRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"FAILED", "REFUNDED"})
    void unpaidOrRefundedPaymentCannotBeUsedEvenWhenTutorDidNotAttend(PaymentStatus status) {
        booking.setNotHeldReason(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);
        payment.setStatus(status);
        stubPaymentRead();

        PaymentResponse response = service.getPaymentForBooking(student, booking.getId());

        assertThat(response.isCanRefund()).isFalse();
        assertThat(response.isCanReschedule()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(LessonNotHeldReason.class)
    void refundEndpointServiceEnforcesTheSameEligibilityRule(LessonNotHeldReason reason) {
        booking.setNotHeldReason(reason);
        when(bookingRepository.findWithLockingById(booking.getId()))
                .thenReturn(Optional.of(booking));
        when(paymentRepository.findByBooking_Id(booking.getId()))
                .thenReturn(Optional.of(payment));

        if (reason == LessonNotHeldReason.STUDENT_DID_NOT_ATTEND) {
            assertThatThrownBy(() -> service.refundPayment(student, booking.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("This booking is not eligible for a refund");
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
            verify(paymentRepository, never()).save(any());
            return;
        }

        when(paymentRepository.save(payment)).thenReturn(payment);
        PaymentResponse refunded = service.refundPayment(student, booking.getId());

        assertThat(refunded.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(refunded.isCanRefund()).isFalse();
        assertThat(refunded.isCanReschedule()).isFalse();
        assertThat(refunded.getId()).isEqualTo(10L);
        assertThat(refunded.getAmount()).isEqualByComparingTo("25.00");
        assertThat(payment.getProviderReference()).isEqualTo("demo-existing-payment");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.NOT_HELD);
        verify(paymentRepository).save(payment);
    }

    @Test
    void notHeldWithoutKnownReasonDoesNotAutomaticallyGrantCompensation() {
        stubPaymentRead();

        PaymentResponse response = service.getPaymentForBooking(student, booking.getId());

        assertThat(response.isCanRefund()).isFalse();
        assertThat(response.isCanReschedule()).isFalse();
    }

    @Test
    void completedLessonDoesNotGrantCompensationFromAnOldReason() {
        booking.setStatus(BookingStatus.COMPLETED);
        booking.setNotHeldReason(LessonNotHeldReason.TUTOR_COULD_NOT_ATTEND);
        stubPaymentRead();

        PaymentResponse response = service.getPaymentForBooking(student, booking.getId());

        assertThat(response.isCanRefund()).isFalse();
        assertThat(response.isCanReschedule()).isFalse();
    }

    @Test
    void completedLessonDoesNotGrantCompensation() {
        booking.setStatus(BookingStatus.COMPLETED);
        stubPaymentRead();

        PaymentResponse response = service.getPaymentForBooking(student, booking.getId());

        assertThat(response.isCanRefund()).isFalse();
        assertThat(response.isCanReschedule()).isFalse();
    }

    private void stubPaymentRead() {
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(paymentRepository.findByBooking_Id(booking.getId())).thenReturn(Optional.of(payment));
    }
}
