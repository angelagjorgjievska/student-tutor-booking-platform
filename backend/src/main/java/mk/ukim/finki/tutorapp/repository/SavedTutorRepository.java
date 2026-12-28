package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.SavedTutor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

@Repository
public interface SavedTutorRepository extends JpaRepository<SavedTutor, Long> {

    List<SavedTutor> findAllByStudent_IdOrderByCreatedAtDesc(
            Long studentId
    );

    boolean existsByStudent_IdAndTutor_Id(
            Long studentId,
            Long tutorId
    );

    void deleteByStudent_IdAndTutor_Id(
            Long studentId,
            Long tutorId
    );

    @Modifying
    @Query(value = """
        insert into saved_tutors (student_id, tutor_id)
        values (:studentId, :tutorId)
        on conflict (student_id, tutor_id) do nothing
        """, nativeQuery = true)
    void insertIfAbsent(
            @Param("studentId") Long studentId,
            @Param("tutorId") Long tutorId
    );
}