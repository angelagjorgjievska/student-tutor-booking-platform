package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.BookingIssue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import mk.ukim.finki.tutorapp.model.enumerations.BookingIssueStatus;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingIssueRepository extends JpaRepository<BookingIssue, Long>, JpaSpecificationExecutor<BookingIssue> {

    Optional<BookingIssue> findByBooking_IdAndSlot_Id(Long bookingId, Long slotId);

    boolean existsByBooking_IdAndSlot_Id(Long bookingId, Long slotId);

    List<BookingIssue> findAllByBooking_IdOrderByIdDesc(Long bookingId);

    @Query("""
        select issue.booking.id
        from BookingIssue issue
        where issue.id = :issueId
        """)
    Optional<Long> findBookingIdForIssue(
            @Param("issueId") Long issueId
    );

    @Query("""
        select issue from BookingIssue issue
        where issue.booking.id in :bookingIds
          and issue.slot.id = issue.booking.slot.id
        """)
    List<BookingIssue> findForCurrentSlots(@Param("bookingIds") List<Long> bookingIds);

    @Query(value = """
        select issue from BookingIssue issue
        join fetch issue.booking booking
        join fetch booking.student
        join fetch booking.tutor tutor
        join fetch tutor.user
        join fetch booking.subject
        join fetch booking.slot
        join fetch issue.slot
        left join fetch issue.resolvedBy
        where issue.status = :status
        """, countQuery = """
        select count(issue) from BookingIssue issue where issue.status = :status
        """)
    Page<BookingIssue> findReportedIssuesByStatus(@Param("status") BookingIssueStatus status, Pageable pageable);

    long countByStatus(BookingIssueStatus status);
}
