package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.Booking;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

import java.time.LocalDateTime;
import java.util.Collection;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> {
    @Query("""
        select b from Booking b
        where b.student.id = :studentId
          and b.slot.startTime >= :from
          and b.slot.startTime < :to
        order by b.slot.startTime, b.id
        """)
    List<Booking> findStudentCalendar(
            @Param("studentId") Long studentId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Booking> findWithLockingById(Long id);

    Page<Booking> findAllByStudent_Id(Long studentId, Pageable pageable);

    Page<Booking> findAllByTutor_Id(Long tutorId, Pageable pageable);

    Page<Booking> findAllByStudent_IdAndStatus(
            Long studentId,
            BookingStatus status,
            Pageable pageable
    );

    Page<Booking> findAllByTutor_IdAndStatus(
            Long tutorId,
            BookingStatus status,
            Pageable pageable
    );

    Page<Booking> findAllByStudent_IdAndStatusInAndSlot_EndTimeAfter(
            Long studentId,
            Collection<BookingStatus> statuses,
            LocalDateTime now,
            Pageable pageable
    );

    Page<Booking> findAllByTutor_IdAndStatusInAndSlot_EndTimeAfter(
            Long tutorId,
            Collection<BookingStatus> statuses,
            LocalDateTime now,
            Pageable pageable
    );

    long countByStatus(BookingStatus status);

    long countByTutor_Id(Long tutorId);

    long countByTutor_IdAndStatus(Long tutorId, BookingStatus status);

    @Query("""
        select b.tutor.id, count(b)
        from Booking b
        where b.tutor.id in :tutorIds and b.status = :status
        group by b.tutor.id
        """)
    List<Object[]> countCompletedBookingsByTutorIds(
            @Param("tutorIds") List<Long> tutorIds,
            @Param("status") BookingStatus status
    );

    long countByTutor_IdAndStatusAndCancelledBy(Long tutorId, BookingStatus status, Role cancelledBy);

    @Query("""
        select b.tutor.id, count(b),
               sum(case when b.status = :status and b.cancelledBy = :cancelledBy then 1 else 0 end)
        from Booking b
        where b.tutor.id in :tutorIds
        group by b.tutor.id
        """)
    List<Object[]> countBookingsByTutorIds(
            @Param("tutorIds") List<Long> tutorIds,
            @Param("status") BookingStatus status,
            @Param("cancelledBy") Role cancelledBy
    );

    long countByStudent_Id(Long studentId);

    long countByStudent_IdAndStatusAndCancelledBy(Long studentId, BookingStatus status, Role cancelledBy);

    @Query("""
        select count(distinct b.subject.id)
        from Booking b
        where b.student.id = :studentId
          and (
              b.status = :completedStatus
              or (
                  b.status in :activeStatuses
                  and b.slot.endTime > :now
              )
          )
        """)
    long countStudentSubjects(
            @Param("studentId") Long studentId,
            @Param("completedStatus") BookingStatus completedStatus,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses,
            @Param("now") LocalDateTime now
    );

    @Query("""
    select b
    from Booking b
    join fetch b.student
    join fetch b.slot
    where b.tutor.id = :tutorId
      and b.slot.id in :slotIds
      and b.status <> :excludedStatus
    """)
    List<Booking> findCalendarBookings(
            @Param("tutorId") Long tutorId,
            @Param("slotIds") Collection<Long> slotIds,
            @Param("excludedStatus") BookingStatus excludedStatus
    );
}
