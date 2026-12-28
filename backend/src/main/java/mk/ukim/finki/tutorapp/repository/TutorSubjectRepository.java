package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.TutorSubject;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TutorSubjectRepository extends JpaRepository<TutorSubject, Long> {
    @EntityGraph(attributePaths = "subject")
    List<TutorSubject> findAllByTutorProfile_Id(Long tutorProfileId);

    List<TutorSubject> findAllBySubject_Id(Long subjectId);

    @EntityGraph(attributePaths = "subject")
    List<TutorSubject> findAllByTutorProfile_IdIn(List<Long> tutorProfileIds);

    boolean existsByTutorProfile_IdAndSubject_Id(Long tutorProfileId, Long subjectId);

    Optional<TutorSubject> findByTutorProfile_IdAndSubject_Id(Long tutorProfileId, Long subjectId);


}
