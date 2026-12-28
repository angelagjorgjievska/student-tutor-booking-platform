package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.TutorProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TutorProfileRepository extends JpaRepository<TutorProfile, Long> {

    Optional<TutorProfile> findByUser_Id(Long userId);

    @EntityGraph(attributePaths = "user")
    List<TutorProfile> findAllByIdIn(List<Long> ids);

    boolean existsByUser_Id(Long userId);

    @Query("""
        select profile
        from TutorProfile profile
        where profile.averageRating > :rating
          and exists (
              select 1
              from TutorSubject offeredSubject
              where offeredSubject.tutorProfile = profile
                and offeredSubject.price > 0
          )
        order by profile.averageRating desc,
                 (select count(b) from Booking b
                  where b.tutor = profile and b.status = COMPLETED) desc,
                 profile.id asc
        """)
    List<TutorProfile> findFeaturedTutors(
            @Param("rating") Double rating,
            Pageable pageable
    );

    @Query(
            value = """
                    select tp
                    from TutorProfile tp
                    join tp.user u
                    where exists (
                        select 1
                        from TutorSubject offeredSubject
                        where offeredSubject.tutorProfile = tp
                          and offeredSubject.price > 0
                    )
                    and (:subjectId is null or exists (
                        select 1
                        from TutorSubject ts
                        where ts.tutorProfile = tp
                          and ts.subject.id = :subjectId
                    ))
                    and (
                        cast(:search as String) is null
                        or lower(tp.headline) like concat('%', cast(:search as String), '%')
                        or lower(tp.bio) like concat('%', cast(:search as String), '%')
                        or lower(u.name) like concat('%', cast(:search as String), '%')
                        or lower(u.surname) like concat('%', cast(:search as String), '%')
                        or lower(u.email) like concat('%', cast(:search as String), '%')
                        or exists (
                            select 1
                            from TutorSubject ts
                            join ts.subject s
                            where ts.tutorProfile = tp
                              and lower(s.name) like concat('%', cast(:search as String), '%')
                        )
                    )
                    and (:minRating is null or coalesce(tp.averageRating, 0) >= :minRating)
                    and ((:minPrice is null and :maxPrice is null) or exists (
                        select 1
                        from TutorSubject ts
                        where ts.tutorProfile = tp
                          and (:subjectId is null or ts.subject.id = :subjectId)
                          and ts.price = (
                              select min(priceSubject.price)
                              from TutorSubject priceSubject
                              where priceSubject.tutorProfile = tp
                                and (:subjectId is null
                                     or priceSubject.subject.id = :subjectId)
                          )
                          and (:minPrice is null or ts.price >= :minPrice)
                          and (:maxPrice is null or ts.price <= :maxPrice)
                    ))
                    and (:hasAvailabilityFilter = false or exists (
                        select 1
                        from AvailabilitySlot slot
                        where slot.tutor = tp
                          and slot.booked = false
                          and slot.withdrawn = false
                          and slot.startTime > :availableNow
                          and slot.endTime = slot.startTime + 60 minute
                          and slot.startTime >= :availableFrom
                          and slot.startTime < :availableTo
                    ))
                    and (:hasAvailabilityDates = false or exists (
                        select 1
                        from AvailabilitySlot slot
                        where slot.tutor = tp
                          and slot.booked = false
                          and slot.withdrawn = false
                          and slot.startTime > :availableNow
                          and slot.endTime = slot.startTime + 60 minute
                          and cast(slot.startTime as LocalDate) in (:availabilityDates)
                    ))
                    order by
                        case when :sort = 'topRated'
                            then coalesce(tp.averageRating, 0) end desc,
                        case when :sort = 'mostReviews' then (
                            select count(r)
                            from Review r
                            where r.tutor = tp
                        ) end desc,
                        case when :sort = 'priceAsc' then coalesce((
                            select min(priceSort.price)
                            from TutorSubject priceSort
                            where priceSort.tutorProfile = tp
                              and (:subjectId is null
                                   or priceSort.subject.id = :subjectId)
                        ), 999999999) end asc,
                        case when :sort = 'priceDesc' then coalesce((
                            select min(priceSort.price)
                            from TutorSubject priceSort
                            where priceSort.tutorProfile = tp
                              and (:subjectId is null
                                   or priceSort.subject.id = :subjectId)
                        ), 0) end desc,
                        tp.id asc
                    """,
            countQuery = """
                    select count(tp)
                    from TutorProfile tp
                    join tp.user u
                    where exists (
                        select 1
                        from TutorSubject offeredSubject
                        where offeredSubject.tutorProfile = tp
                          and offeredSubject.price > 0
                    )
                    and (:subjectId is null or exists (
                        select 1
                        from TutorSubject ts
                        where ts.tutorProfile = tp
                          and ts.subject.id = :subjectId
                    ))
                    and (
                        cast(:search as String) is null
                        or lower(tp.headline) like concat('%', cast(:search as String), '%')
                        or lower(tp.bio) like concat('%', cast(:search as String), '%')
                        or lower(u.name) like concat('%', cast(:search as String), '%')
                        or lower(u.surname) like concat('%', cast(:search as String), '%')
                        or lower(u.email) like concat('%', cast(:search as String), '%')
                        or exists (
                            select 1
                            from TutorSubject ts
                            join ts.subject s
                            where ts.tutorProfile = tp
                              and lower(s.name) like concat('%', cast(:search as String), '%')
                        )
                    )
                    and (:minRating is null or coalesce(tp.averageRating, 0) >= :minRating)
                    and ((:minPrice is null and :maxPrice is null) or exists (
                        select 1
                        from TutorSubject ts
                        where ts.tutorProfile = tp
                          and (:subjectId is null or ts.subject.id = :subjectId)
                          and ts.price = (
                              select min(priceSubject.price)
                              from TutorSubject priceSubject
                              where priceSubject.tutorProfile = tp
                                and (:subjectId is null
                                     or priceSubject.subject.id = :subjectId)
                          )
                          and (:minPrice is null or ts.price >= :minPrice)
                          and (:maxPrice is null or ts.price <= :maxPrice)
                    ))
                    and (:hasAvailabilityFilter = false or exists (
                        select 1
                        from AvailabilitySlot slot
                        where slot.tutor = tp
                          and slot.booked = false
                          and slot.withdrawn = false
                          and slot.startTime > :availableNow
                          and slot.endTime = slot.startTime + 60 minute
                          and slot.startTime >= :availableFrom
                          and slot.startTime < :availableTo
                    ))
                    and (:hasAvailabilityDates = false or exists (
                        select 1
                        from AvailabilitySlot slot
                        where slot.tutor = tp
                          and slot.booked = false
                          and slot.withdrawn = false
                          and slot.startTime > :availableNow
                          and slot.endTime = slot.startTime + 60 minute
                          and cast(slot.startTime as LocalDate) in (:availabilityDates)
                    ))
                    """
    )
    Page<TutorProfile> searchTutors(
            @Param("subjectId") Long subjectId,
            @Param("search") String search,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("minRating") Double minRating,
            @Param("hasAvailabilityFilter") boolean hasAvailabilityFilter,
            @Param("availableFrom") LocalDateTime availableFrom,
            @Param("availableTo") LocalDateTime availableTo,
            @Param("hasAvailabilityDates") boolean hasAvailabilityDates,
            @Param("availabilityDates") List<LocalDate> availabilityDates,
            @Param("availableNow") LocalDateTime availableNow,
            @Param("sort") String sort,
            Pageable pageable
    );
}
