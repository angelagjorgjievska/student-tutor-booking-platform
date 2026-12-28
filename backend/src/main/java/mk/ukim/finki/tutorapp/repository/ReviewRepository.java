package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.Review;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    boolean existsByBooking_Id(Long bookingId);

    @Query("select r.booking.id from Review r where r.booking.id in :bookingIds")
    Set<Long> findReviewedBookingIds(
            @Param("bookingIds") List<Long> bookingIds
    );

    List<Review> findAllByTutor_Id(Long tutorId);

    List<Review> findAllByTutor_IdAndBooking_Status(Long tutorId, BookingStatus status);

    @Query("""
        select avg(r.rating) from Review r
        where r.tutor.id = :tutorId
          and r.booking.status = mk.ukim.finki.tutorapp.model.enumerations.BookingStatus.COMPLETED
        """)
    Double averageRatingForTutor(Long tutorId);

    @Query("""
        select avg(r.rating) from Review r
        where r.booking.status = mk.ukim.finki.tutorapp.model.enumerations.BookingStatus.COMPLETED
        """)
    Double averageRating();

    long countByTutor_Id(Long tutorId);

    long countByTutor_IdAndBooking_Status(Long tutorId, BookingStatus status);

    @Query("""
        select r.tutor.id, count(r) from Review r
        where r.tutor.id in :tutorIds
          and r.booking.status = mk.ukim.finki.tutorapp.model.enumerations.BookingStatus.COMPLETED
        group by r.tutor.id
        """)
    List<Object[]> countReviewsByTutorIds(List<Long> tutorIds);

    Optional<Review> findByBooking_IdAndStudent_Id(Long bookingId, Long studentId);

    Optional<Review> findByBooking_IdAndTutor_User_Id(Long bookingId, Long tutorUserId);
}
