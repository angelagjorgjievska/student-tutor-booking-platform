package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.BookingHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

@Repository
public interface BookingHistoryRepository
        extends JpaRepository<BookingHistory, Long> {

    List<BookingHistory> findAllByBooking_IdOrderByCreatedAtAscIdAsc(
            Long bookingId
    );

    @Query("""
        select h
        from BookingHistory h
        join fetch h.booking b
        join fetch b.student
        join fetch h.changedBy
        left join fetch h.previousSlot previousSlot
        join fetch h.newSlot newSlot
        where b.tutor.id = :tutorId
          and h.action in :actions
          and (
              previousSlot.id in :slotIds
              or newSlot.id in :slotIds
          )
        order by h.createdAt asc, h.id asc
        """)
    List<BookingHistory> findCalendarHistory(
            @Param("tutorId") Long tutorId,
            @Param("slotIds") List<Long> slotIds,
            @Param("actions") List<BookingHistoryAction> actions
    );
}
