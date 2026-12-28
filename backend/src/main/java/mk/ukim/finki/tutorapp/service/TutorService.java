package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.PageResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileRequest;
import mk.ukim.finki.tutorapp.model.dto.TutorProfileResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface TutorService {
    TutorProfileResponse createTutorProfile(User user, TutorProfileRequest request);
    TutorProfileResponse getTutorProfileByUserId(Long id);

    List<TutorProfileResponse> getTutorProfilesByIds(List<Long> tutorIds);

    List<TutorProfileResponse> getAllTutors();

    List<TutorProfileResponse> getTutorsBySubject(Long subjectId);

    List<TutorProfileResponse> getFeaturedTutors();

    PageResponse<TutorProfileResponse> searchTutors(Long subjectId,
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
                                                    String sort);

    TutorProfileResponse updateTutorProfile(User user, TutorProfileRequest request);

    TutorProfileResponse getMyProfile(User user);
}
