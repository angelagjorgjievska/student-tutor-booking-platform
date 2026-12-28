package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import jakarta.persistence.LockModeType;
import mk.ukim.finki.tutorapp.model.enumerations.BookingHistoryAction;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AvailabilitySlotRepository extends JpaRepository<AvailabilitySlot, Long> {
    @Query("""
    select case when count(slot) > 0 then true else false end
    from AvailabilitySlot slot
    where slot.tutor.id = :tutorId
      and slot.withdrawn = false
      and slot.startTime < :end
      and slot.endTime > :start
    """)
    boolean existsByTutorIdAndStartTimeLessThanAndEndTimeGreaterThan(
            Long tutorId,
            LocalDateTime end,
            LocalDateTime start
    );

    @Query("""
    select slot
    from AvailabilitySlot slot
    where slot.tutor.id = :tutorId
      and slot.withdrawn = false
      and slot.startTime >= :from
      and slot.startTime < :to
    order by slot.startTime asc
    """)
    List<AvailabilitySlot>
    findByTutorIdAndStartTimeGreaterThanEqualAndStartTimeLessThanOrderByStartTimeAsc(
            Long tutorId,
            LocalDateTime from,
            LocalDateTime to
    );

    @Query("""
        select slot
        from AvailabilitySlot slot
        where slot.tutor.id in :tutorIds
          and slot.booked = false
          and slot.withdrawn = false
          and slot.startTime > :now
          and slot.endTime = slot.startTime + 60 minute
          and exists (
            select 1
            from TutorGoogleConnection connection
            where connection.tutorUserId = slot.tutor.user.id
              and connection.status = CONNECTED
          )
        order by slot.tutor.id asc, slot.startTime asc
        """)
    List<AvailabilitySlot> findFutureAvailableSlotsForTutors(
            List<Long> tutorIds,
            LocalDateTime now
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AvailabilitySlot> findWithLockingById(Long id);

    @Query("""
        select slot
        from AvailabilitySlot slot
        where slot.tutor.id = :tutorId
          and slot.startTime >= :from
          and slot.startTime < :to
          and (
              slot.withdrawn = false
              or exists (
                  select history.id
                  from BookingHistory history
                  where history.newSlot = slot
                    and history.action = :cancelledAction
                    and history.changedBy.role = :tutorRole
              )
          )
        order by slot.startTime asc
        """)
    List<AvailabilitySlot> findTutorCalendarSlots(
            Long tutorId,
            LocalDateTime from,
            LocalDateTime to,
            BookingHistoryAction cancelledAction,
            Role tutorRole
    );
}
