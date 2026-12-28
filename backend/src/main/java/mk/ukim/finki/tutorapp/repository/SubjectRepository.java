package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.Subject;
import mk.ukim.finki.tutorapp.model.enumerations.SubjectStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubjectRepository extends JpaRepository<Subject, Long> {
    boolean existsByNameIgnoreCase(String name);

    List<Subject> findAllByStatus(SubjectStatus status);

    long countByStatus(SubjectStatus status);

    Optional<Subject> findByNameIgnoreCase(String name);

    List<Subject> findAllByProposedBy_IdOrderByIdDesc(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Subject s where s.id = :id")
    Optional<Subject> findByIdForReview(@Param("id") Long id);

    List<Subject> findAllByProposedByIsNotNullOrderByIdDesc();

    @Query("""
        select ts.subject.id, count(distinct ts.tutorProfile.id)
        from TutorSubject ts
        group by ts.subject.id
        """)
    List<Object[]> countTutorsBySubject();
}
