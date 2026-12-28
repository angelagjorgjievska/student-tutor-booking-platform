package mk.ukim.finki.tutorapp.repository;

import mk.ukim.finki.tutorapp.model.LessonMaterial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LessonMaterialRepository extends JpaRepository<LessonMaterial, Long> {
    List<LessonMaterial> findAllByBooking_IdOrderByCreatedAtDesc(Long bookingId);

    List<LessonMaterial> findAllByStudent_IdOrderByCreatedAtDesc(Long studentId);

    List<LessonMaterial> findAllByTutor_User_IdOrderByCreatedAtDescIdDesc(Long tutorUserId);
}
