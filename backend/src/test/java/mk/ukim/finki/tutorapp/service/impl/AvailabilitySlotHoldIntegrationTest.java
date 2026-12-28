package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.TutorappApplication;
import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.UserRepository;
import mk.ukim.finki.tutorapp.repository.TutorGoogleConnectionRepository;
import mk.ukim.finki.tutorapp.service.AvailabilitySlotService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = TutorappApplication.class)
@ActiveProfiles("test")
class AvailabilitySlotHoldIntegrationTest {

    @Autowired
    private AvailabilitySlotService slotService;

    @Autowired
    private AvailabilitySlotRepository slotRepository;

    @Autowired
    private TutorProfileRepository tutorRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TestData data;

    @MockitoBean
    private TutorGoogleConnectionRepository googleConnectionRepository;

    @BeforeEach
    void createSlotAndParticipants() {
        syncSequence("users");
        syncSequence("tutor_profiles");
        syncSequence("availability_slots");

        User tutorUser = createUser(Role.TUTOR);
        User firstStudent = createUser(Role.STUDENT);
        User secondStudent = createUser(Role.STUDENT);

        TutorProfile tutor = new TutorProfile();
        tutor.setUser(tutorUser);
        tutor = tutorRepository.saveAndFlush(tutor);
        when(googleConnectionRepository.hasConnectedAccount(tutorUser.getId())).thenReturn(true);

        LocalDateTime start = LocalDateTime.now().plusDays(2).withNano(0);
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setTutor(tutor);
        slot.setStartTime(start);
        slot.setEndTime(start.plusHours(1));
        slot = slotRepository.saveAndFlush(slot);

        data = new TestData(tutorUser, tutor, firstStudent, secondStudent, slot);
    }

    @AfterEach
    void removeTestFixtures() {
        if (data == null) return;

        slotRepository.deleteById(data.slot().getId());
        tutorRepository.deleteById(data.tutor().getId());
        userRepository.deleteAllById(List.of(
                data.tutorUser().getId(),
                data.firstStudent().getId(),
                data.secondStudent().getId()
        ));
    }

    @Test
    void secondStudentWaitsForFirstTransactionAndCannotReplaceItsHold() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        AtomicReference<Future<LocalDateTime>> secondAttempt = new AtomicReference<>();
        CountDownLatch secondStarted = new CountDownLatch(1);
        var executor = Executors.newSingleThreadExecutor();

        try {
            LocalDateTime firstExpiry = transaction.execute(status -> {
                LocalDateTime heldUntil = slotService.holdSlot(
                        data.firstStudent(), data.slot().getId());

                secondAttempt.set(executor.submit(() -> {
                    secondStarted.countDown();
                    return slotService.holdSlot(data.secondStudent(), data.slot().getId());
                }));

                try {
                    assertThat(secondStarted.await(10, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Interrupted while starting competing hold", exception);
                }

                // Keep the first transaction open while the second request is in progress.
                assertThatThrownBy(() -> secondAttempt.get().get(500, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);

                return heldUntil;
            });

            assertThatThrownBy(() -> secondAttempt.get().get(10, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(ConflictException.class)
                    .hasRootCauseMessage("Slot is temporarily held by another student");

            AvailabilitySlot saved = slotRepository.findById(data.slot().getId()).orElseThrow();
            assertThat(saved.getHeldBy().getId()).isEqualTo(data.firstStudent().getId());
            assertThat(saved.getHeldUntil()).isCloseTo(firstExpiry, within(1, ChronoUnit.MICROS));
            assertThat(saved.isBooked()).isFalse();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void expiredHoldCanBeTransferredToAnotherStudentInTheDatabase() {
        AvailabilitySlot slot = data.slot();
        slot.setHeldBy(data.firstStudent());
        slot.setHeldUntil(LocalDateTime.now().minusMinutes(1).withNano(0));
        slotRepository.saveAndFlush(slot);

        LocalDateTime before = LocalDateTime.now();
        LocalDateTime heldUntil = slotService.holdSlot(data.secondStudent(), slot.getId());
        LocalDateTime after = LocalDateTime.now();

        AvailabilitySlot saved = slotRepository.findById(slot.getId()).orElseThrow();
        assertThat(saved.getHeldBy().getId()).isEqualTo(data.secondStudent().getId());
        assertThat(saved.getHeldUntil()).isCloseTo(heldUntil, within(1, ChronoUnit.MICROS));
        assertThat(heldUntil).isBetween(before.plusMinutes(5), after.plusMinutes(5));
        assertThat(saved.isBooked()).isFalse();
    }

    private User createUser(Role role) {
        String key = "hold-" + UUID.randomUUID();
        return userRepository.saveAndFlush(User.builder()
                .username(key)
                .email(key + "@example.com")
                .password("encoded-test-password")
                .role(role)
                .build());
    }

    private void syncSequence(String table) {
        jdbcTemplate.execute("select setval(pg_get_serial_sequence('" + table + "', 'id'), "
                + "coalesce((select max(id) from " + table + "), 1), "
                + "exists(select 1 from " + table + "))");
    }

    private record TestData(User tutorUser, TutorProfile tutor, User firstStudent,
                            User secondStudent, AvailabilitySlot slot) {
    }
}
