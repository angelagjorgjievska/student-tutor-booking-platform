package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.AvailabilitySlot;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.TutorSubject;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.PageResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorSubjectResponse;
import mk.ukim.finki.tutorapp.model.enumerations.BookingStatus;
import mk.ukim.finki.tutorapp.model.enumerations.Role;
import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import mk.ukim.finki.tutorapp.model.exceptions.ConflictException;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.AvailabilitySlotRepository;
import mk.ukim.finki.tutorapp.repository.BookingRepository;
import mk.ukim.finki.tutorapp.repository.ReviewRepository;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.repository.TutorSubjectRepository;
import mk.ukim.finki.tutorapp.service.TutorService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TutorServiceImpl implements TutorService {
    private final TutorProfileRepository tutorRepository;
    private final TutorSubjectRepository tutorSubjectRepository;
    private final ReviewRepository reviewRepository;
    private final AvailabilitySlotRepository availabilitySlotRepository;
    private final BookingRepository bookingRepository;


    public TutorServiceImpl(TutorProfileRepository tutorRepository,
                            TutorSubjectRepository tutorSubjectRepository,
                            ReviewRepository reviewRepository,
                            AvailabilitySlotRepository availabilitySlotRepository,
                            BookingRepository bookingRepository) {
        this.tutorRepository = tutorRepository;
        this.tutorSubjectRepository = tutorSubjectRepository;
        this.reviewRepository = reviewRepository;
        this.availabilitySlotRepository = availabilitySlotRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    @Transactional
    public TutorProfileResponse createTutorProfile(User user, TutorProfileRequest request) {

        if (tutorRepository.existsByUser_Id(user.getId())) {
            throw new ConflictException("Tutor profile already exists for this user");
        }

        TutorProfile profile = new TutorProfile();
        profile.setUser(user);
        profile.setHeadline(trimToNull(request.getHeadline()));
        profile.setBio(trimToNull(request.getBio()));
        profile.setProfileImageUrl(trimToNull(request.getProfileImageUrl()));
        profile.setAverageRating(0.0);
        profile.setTotalSessions(0);

        tutorRepository.save(profile);

        return mapToResponse(profile);
    }

    @Override
    @Transactional(readOnly = true)
    public TutorProfileResponse getMyProfile(User user) {

        TutorProfile profile = tutorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        return mapToResponse(profile);
    }

    @Override
    @Transactional(readOnly = true)
    public TutorProfileResponse getTutorProfileByUserId(Long userId) {

        TutorProfile profile = tutorRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Tutor not found"));

        TutorProfileResponse response = mapToResponse(profile);
        response.setEmail(profile.getUser().getEmail());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TutorProfileResponse> getTutorProfilesByIds(List<Long> tutorIds) {
        if (tutorIds.isEmpty()) {
            return List.of();
        }
        Map<Long, TutorProfile> profilesById = tutorRepository.findAllByIdIn(tutorIds).stream()
                .collect(Collectors.toMap(TutorProfile::getId, profile -> profile));
        List<TutorProfile> profiles = tutorIds.stream()
                .map(profilesById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
        return mapTutorResponses(profiles, subjectsByTutorId(profiles));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TutorProfileResponse> getAllTutors() {
        List<TutorProfile> profiles = tutorRepository.findAll();
        Map<Long, List<TutorSubject>> subjectsByTutor = subjectsByTutorId(profiles);
        List<TutorProfile> availableProfiles = profiles.stream()
                .filter(profile -> subjectsByTutor.getOrDefault(profile.getId(), List.of()).stream().anyMatch(
                        subject -> subject.getPrice() != null
                                && subject.getPrice().signum() > 0
                ))
                .toList();
        return mapTutorResponses(availableProfiles, subjectsByTutor);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TutorProfileResponse> getTutorsBySubject(Long subjectId) {
        List<TutorProfile> profiles = tutorSubjectRepository.findAllBySubject_Id(subjectId)
                .stream()
                .filter(subject -> subject.getPrice() != null
                        && subject.getPrice().signum() > 0)
                .map(TutorSubject::getTutorProfile)
                .distinct()
                .toList();
        return mapTutorResponses(profiles, subjectsByTutorId(profiles));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TutorProfileResponse> getFeaturedTutors() {
        List<TutorProfile> profiles = tutorRepository.findFeaturedTutors(
                0.0,
                org.springframework.data.domain.PageRequest.of(0, 3)
        );
        return mapTutorResponses(profiles, subjectsByTutorId(profiles));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TutorProfileResponse> searchTutors(Long subjectId,
                                                           String search,
                                                           BigDecimal minPrice,
                                                           BigDecimal maxPrice,
                                                           Double minRating,
                                                           LocalDate availabilityDate,
                                                           LocalDate availabilityFrom,
                                                           LocalDate availabilityTo,
                                                           List<LocalDate> availabilityDates,
                                                           int page,
                                                           int size,
                                                           String sort) {
        validateSearchFilters(minPrice, maxPrice, minRating, availabilityDate, availabilityFrom, availabilityTo, page, size);

        LocalDateRange availabilityRange = resolveAvailabilityRange(availabilityDate, availabilityFrom, availabilityTo);

        boolean hasAvailabilityDates =
                availabilityDates != null && !availabilityDates.isEmpty();

        List<LocalDate> datesForQuery = hasAvailabilityDates
                ? availabilityDates
                : List.of(LocalDate.now());

        Page<TutorProfile> result = tutorRepository.searchTutors(
                subjectId,
                normalizeSearch(search),
                minPrice,
                maxPrice,
                minRating,
                availabilityRange != null,
                availabilityRange == null ? null : availabilityRange.from().atStartOfDay(),
                availabilityRange == null ? null : availabilityRange.to().plusDays(1).atStartOfDay(),
                hasAvailabilityDates,
                datesForQuery,
                LocalDateTime.now(),
                normalizeSort(sort),
                PageRequest.of(page, size)
        );

        return toPageResponse(result);
    }

    @Override
    @Transactional
    public TutorProfileResponse updateTutorProfile(User user, TutorProfileRequest request) {

        TutorProfile profile = tutorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));

        profile.setHeadline(trimToNull(request.getHeadline()));
        profile.setBio(trimToNull(request.getBio()));
        profile.setProfileImageUrl(trimToNull(request.getProfileImageUrl()));

        tutorRepository.save(profile);

        return mapToResponse(profile);
    }

    private TutorProfileResponse mapToResponse(TutorProfile profile) {

        TutorProfileResponse response = new TutorProfileResponse();

        response.setId(profile.getId());
        response.setUserId(profile.getUser().getId());
        response.setName(profile.getUser().getName());
        response.setSurname(profile.getUser().getSurname());
        response.setEmail(profile.getUser().getEmail());
        response.setHeadline(profile.getHeadline());
        response.setBio(profile.getBio());
        response.setProfileImageUrl(profile.getProfileImageUrl());

        response.setAverageRating(profile.getAverageRating());
        response.setTotalSessions(Math.toIntExact(
                bookingRepository.countByTutor_IdAndStatus(profile.getId(), BookingStatus.COMPLETED)));
        response.setReviewCount(reviewRepository.countByTutor_IdAndBooking_Status(profile.getId(), BookingStatus.COMPLETED));
        response.setTutorCancellationRate(tutorCancellationRate(profile.getId()));
        availabilitySlotRepository
                .findFutureAvailableSlotsForTutors(
                        List.of(profile.getId()),
                        LocalDateTime.now()
                )
                .stream()
                .findFirst()
                .ifPresent(slot -> {
                    response.setNextAvailableSlot(slot.getStartTime());
                    response.setAvailabilityLabel(
                            availabilityLabel(slot.getStartTime())
                    );
                });

        List<TutorSubjectResponse> subjects =
                tutorSubjectRepository.findAllByTutorProfile_Id(profile.getId())
                        .stream()
                        .map(ts -> {
                            TutorSubjectResponse res = new TutorSubjectResponse();
                            res.setId(ts.getId());
                            res.setSubjectId(ts.getSubject().getId());
                            res.setSubjectName(ts.getSubject().getName());
                            res.setPrice(ts.getPrice());
                            return res;
                        })
                        .toList();

        response.setSubjects(subjects);

        return response;
    }

    private PageResponse<TutorProfileResponse> toPageResponse(Page<TutorProfile> result) {
        List<TutorProfile> profiles = result.getContent();
        return PageResponse.<TutorProfileResponse>builder()
                .content(mapTutorResponses(profiles, subjectsByTutorId(profiles)))
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .last(result.isLast())
                .build();
    }

    private List<TutorProfileResponse> mapTutorResponses(List<TutorProfile> profiles,
                                                        Map<Long, List<TutorSubject>> subjectsByTutor) {
        Map<Long, Long> reviewCounts = reviewCountsByTutorId(profiles);
        Map<Long, LocalDateTime> nextSlots = nextSlotsByTutorId(profiles);
        Map<Long, Double> cancellationRates = cancellationRatesByTutorId(profiles);
        Map<Long, Long> completedCounts = profiles.isEmpty() ? Map.of()
                : bookingRepository.countCompletedBookingsByTutorIds(tutorIds(profiles), BookingStatus.COMPLETED)
                .stream().collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
        return profiles.stream()
                .map(profile -> mapToResponse(
                        profile,
                        subjectsByTutor.getOrDefault(profile.getId(), List.of()),
                        reviewCounts.getOrDefault(profile.getId(), 0L),
                        nextSlots.get(profile.getId()),
                        cancellationRates.getOrDefault(profile.getId(), 0.0),
                        completedCounts.getOrDefault(profile.getId(), 0L)
                ))
                .toList();
    }

    private Map<Long, Double> cancellationRatesByTutorId(List<TutorProfile> profiles) {
        List<Long> tutorIds = tutorIds(profiles);
        if (tutorIds.isEmpty()) {
            return Map.of();
        }
        return bookingRepository.countBookingsByTutorIds(tutorIds, BookingStatus.CANCELLED, Role.TUTOR)
                .stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> ((Number) row[1]).longValue() == 0 ? 0.0
                                : ((Number) row[2]).longValue() * 100.0 / ((Number) row[1]).longValue()
                ));
    }

    private Map<Long, Long> reviewCountsByTutorId(List<TutorProfile> profiles) {
        List<Long> tutorIds = tutorIds(profiles);
        if (tutorIds.isEmpty()) {
            return Map.of();
        }

        return reviewRepository.countReviewsByTutorIds(tutorIds)
                .stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Long) row[1]
                ));
    }

    private Map<Long, LocalDateTime> nextSlotsByTutorId(List<TutorProfile> profiles) {
        List<Long> tutorIds = tutorIds(profiles);
        if (tutorIds.isEmpty()) {
            return Map.of();
        }

        return availabilitySlotRepository.findFutureAvailableSlotsForTutors(tutorIds, LocalDateTime.now())
                .stream()
                .collect(Collectors.toMap(
                        slot -> slot.getTutor().getId(),
                        AvailabilitySlot::getStartTime,
                        (first, ignored) -> first
                ));
    }

    private Map<Long, List<TutorSubject>> subjectsByTutorId(List<TutorProfile> profiles) {
        List<Long> tutorIds = tutorIds(profiles);

        if (tutorIds.isEmpty()) {
            return Map.of();
        }

        return tutorSubjectRepository.findAllByTutorProfile_IdIn(tutorIds)
                .stream()
                .collect(Collectors.groupingBy(ts -> ts.getTutorProfile().getId()));
    }

    private TutorProfileResponse mapToResponse(TutorProfile profile,
                                               List<TutorSubject> tutorSubjects,
                                               Long reviewCount,
                                               LocalDateTime nextAvailableSlot,
                                               double cancellationRate,
                                               long completedCount) {
        TutorProfileResponse response = new TutorProfileResponse();

        response.setId(profile.getId());
        response.setUserId(profile.getUser().getId());
        response.setName(profile.getUser().getName());
        response.setSurname(profile.getUser().getSurname());
        response.setEmail(profile.getUser().getEmail());
        response.setHeadline(profile.getHeadline());
        response.setBio(profile.getBio());
        response.setProfileImageUrl(profile.getProfileImageUrl());
        response.setAverageRating(profile.getAverageRating());
        response.setReviewCount(reviewCount);
        response.setNextAvailableSlot(nextAvailableSlot);
        response.setAvailabilityLabel(availabilityLabel(nextAvailableSlot));
        response.setTutorCancellationRate(cancellationRate);
        response.setTotalSessions(Math.toIntExact(completedCount));

        response.setSubjects(tutorSubjects.stream()
                .map(this::mapSubjectToResponse)
                .toList());

        return response;
    }

    private TutorSubjectResponse mapSubjectToResponse(TutorSubject ts) {
        TutorSubjectResponse res = new TutorSubjectResponse();
        res.setId(ts.getId());
        res.setSubjectId(ts.getSubject().getId());
        res.setSubjectName(ts.getSubject().getName());
        res.setPrice(ts.getPrice());
        return res;
    }

    private List<Long> tutorIds(List<TutorProfile> profiles) {
        return profiles.stream()
                .map(TutorProfile::getId)
                .toList();
    }

    private String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeSearch(String search) {
        if (search == null || search.trim().isEmpty()) {
            return null;
        }
        return search.trim().toLowerCase(Locale.ROOT);
    }

    private void validateSearchFilters(BigDecimal minPrice,
                                       BigDecimal maxPrice,
                                       Double minRating,
                                       LocalDate availabilityDate,
                                       LocalDate availabilityFrom,
                                       LocalDate availabilityTo,
                                       int page,
                                       int size) {
        if (page < 0) {
            throw new BadRequestException("Page must be zero or greater");
        }
        if (size < 1 || size > 100) {
            throw new BadRequestException("Size must be between 1 and 100");
        }
        if (minPrice != null && minPrice.signum() < 0) {
            throw new BadRequestException("Minimum price cannot be negative");
        }
        if (maxPrice != null && maxPrice.signum() < 0) {
            throw new BadRequestException("Maximum price cannot be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("Minimum price cannot be greater than maximum price");
        }
        if (minRating != null && (minRating < 0 || minRating > 5)) {
            throw new BadRequestException("Minimum rating must be between 0 and 5");
        }
        if (availabilityDate != null && (availabilityFrom != null || availabilityTo != null)) {
            throw new BadRequestException("Use either availabilityDate or availabilityFrom/availabilityTo, not both");
        }
    }

    private String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()
                || sort.equalsIgnoreCase("topRated")
                || sort.equalsIgnoreCase("ratingDesc")) {
            return "topRated";
        }
        if (sort.equalsIgnoreCase("mostReviews")) {
            return "mostReviews";
        }
        if (sort.equalsIgnoreCase("priceAsc")) {
            return "priceAsc";
        }
        if (sort.equalsIgnoreCase("priceDesc")) {
            return "priceDesc";
        }

        throw new BadRequestException("Unsupported tutor sort option");
    }


    // availability filter parametri za tutor search, odnosno sluzhi za browse tutors page koga studentot saka da filtrira tutors spored dostapnost
    private LocalDateRange resolveAvailabilityRange(LocalDate availabilityDate,
                                                    LocalDate availabilityFrom,
                                                    LocalDate availabilityTo) {
        if (availabilityDate != null) {
            return new LocalDateRange(availabilityDate, availabilityDate);
        }
        if (availabilityFrom == null && availabilityTo == null) {
            return null;
        }

        LocalDate from = availabilityFrom == null ? LocalDate.now() : availabilityFrom;
        LocalDate to = availabilityTo == null ? from : availabilityTo;

        if (from.isAfter(to)) {
            throw new BadRequestException("Availability from date cannot be after availability to date");
        }

        return new LocalDateRange(from, to);
    }

    private String availabilityLabel(LocalDateTime nextAvailableSlot) {
        if (nextAvailableSlot == null) {
            return null;
        }

        LocalDate slotDate = nextAvailableSlot.toLocalDate();
        LocalDate today = LocalDate.now();

        LocalDate nextMonday = today.plusDays(
                8 - today.getDayOfWeek().getValue()
        );

        if (slotDate.equals(today)) {
            return "Today";
        }

        if (slotDate.equals(today.plusDays(1))) {
            return "Tomorrow";
        }

        if (!slotDate.isBefore(today) && slotDate.isBefore(nextMonday)) {
            return "This week";
        }

        if (!slotDate.isBefore(nextMonday)
                && slotDate.isBefore(nextMonday.plusWeeks(1))) {
            return "Next week";
        }

        return "Available";
    }

    private double tutorCancellationRate(Long tutorId) {
        long totalBookings = bookingRepository.countByTutor_Id(tutorId);
        if (totalBookings == 0) {
            return 0.0;
        }

        long tutorCancelledBookings = bookingRepository.countByTutor_IdAndStatusAndCancelledBy(
                tutorId,
                BookingStatus.CANCELLED,
                Role.TUTOR
        );

        return (tutorCancelledBookings * 100.0) / totalBookings;
    }

    private record LocalDateRange(LocalDate from, LocalDate to) {
    }
}
