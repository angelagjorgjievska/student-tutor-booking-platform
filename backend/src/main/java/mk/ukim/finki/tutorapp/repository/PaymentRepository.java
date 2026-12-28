package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import mk.ukim.finki.tutorapp.model.dto.AdminPaymentRowResponse;
import mk.ukim.finki.tutorapp.model.enumerations.PaymentStatus;
import mk.ukim.finki.tutorapp.model.Subject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.Collection;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByBooking_Id(Long bookingId);

    @EntityGraph(attributePaths = {"booking", "booking.tutor", "booking.tutor.user", "booking.subject", "booking.slot"})
    List<Payment> findAllByBooking_Student_IdOrderByCreatedAtDesc(Long studentId);

    Page<Payment> findByBooking_Tutor_User_IdOrderByCreatedAtDescIdDesc(Long tutorUserId, Pageable pageable);

    @Query(value = """
        select p
        from Payment p
        join fetch p.booking booking
        join fetch booking.student
        join fetch booking.subject
        where p.booking.tutor.user.id = :tutorUserId
          and (:subjectId is null or p.booking.subject.id = :subjectId)
          and (:status is null or p.status = :status)
        order by p.createdAt desc, p.id desc
        """, countQuery = """
        select count(p) from Payment p
        where p.booking.tutor.user.id = :tutorUserId
          and (:subjectId is null or p.booking.subject.id = :subjectId)
          and (:status is null or p.status = :status)
        """)
    Page<Payment> findTutorPayments(
            @Param("tutorUserId") Long tutorUserId,
            @Param("subjectId") Long subjectId,
            @Param("status") PaymentStatus status,
            Pageable pageable
    );

    @Query("""
        select sum(p.amount)
        from Payment p
        where p.booking.tutor.user.id = :tutorUserId
          and (:subjectId is null or p.booking.subject.id = :subjectId)
          and p.status = :status
          and p.currency = :currency
        """)
    BigDecimal sumTutorPaymentAmounts(
            @Param("tutorUserId") Long tutorUserId,
            @Param("subjectId") Long subjectId,
            @Param("status") PaymentStatus status,
            @Param("currency") String currency
    );

    @Query("""
        select distinct subject
        from Payment p
        join p.booking.subject subject
        where p.booking.tutor.user.id = :tutorUserId
        order by subject.name asc
        """)
    List<Subject> findTutorPaymentSubjects(
            @Param("tutorUserId") Long tutorUserId
    );

    @Query("""
        select new mk.ukim.finki.tutorapp.model.dto.AdminPaymentRowResponse(
            p.id,
            b.id,
            trim(concat(coalesce(student.name, ''), ' ',
                        coalesce(student.surname, ''))),
            trim(concat(coalesce(tutorUser.name, ''), ' ',
                        coalesce(tutorUser.surname, ''))),
            student.email,
            tutorUser.email,
            subject.name,
            p.amount,
            p.currency,
            p.status,
            p.createdAt
        )
        from Payment p
        join p.booking b
        join b.student student
        join b.tutor tutor
        join tutor.user tutorUser
        join b.subject subject
        where (:status is null or p.status = :status)
          and (
              :search = ''
              or lower(concat('PAY-', cast(p.id as string)))
                  like concat('%', :search, '%')
              or lower(concat(coalesce(student.name, ''), ' ',
                              coalesce(student.surname, '')))
                  like concat('%', :search, '%')
              or lower(concat(coalesce(tutorUser.name, ''), ' ',
                              coalesce(tutorUser.surname, '')))
                  like concat('%', :search, '%')
              or lower(subject.name)
                  like concat('%', :search, '%')
              or lower(student.email) like concat('%', :search, '%')
              or lower(tutorUser.email) like concat('%', :search, '%')
          )
        order by p.createdAt desc, p.id desc
        """)
    Page<AdminPaymentRowResponse> findAdminPayments(@Param("search") String search,
                                                    @Param("status") PaymentStatus status,
                                                    Pageable pageable
    );

    long countByCurrencyAndStatus(String currency, PaymentStatus status);

    @Query("""
        select sum(p.amount)
        from Payment p
        where p.currency = :currency
          and p.status in :statuses
        """)
    BigDecimal sumAmountsByCurrencyAndStatuses(@Param("currency") String currency,
                                               @Param("statuses") Collection<PaymentStatus> statuses
    );
}
