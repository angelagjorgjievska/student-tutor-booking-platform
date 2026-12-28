package mk.ukim.finki.tutorapp.model;

import jakarta.persistence.*;
import lombok.*;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import org.hibernate.annotations.CreationTimestamp;
import mk.ukim.finki.tutorapp.model.enumerations.LessonNotHeldReason;

import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tutor_id", nullable = false)
    private TutorProfile tutor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private AvailabilitySlot slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    private String topic;

    private String meetLink;

    @Column(name = "meet_host_email")
    private String meetHostEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "not_held_reason", length = 50)
    private LessonNotHeldReason notHeldReason;

    @Column(name = "not_held_description", length = 1000)
    private String notHeldDescription;

    @Enumerated(EnumType.STRING)
    private Role cancelledBy;

    @Column(length = 1000)
    private String cancellationReason;

    private LocalDateTime cancelledAt;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
