package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.TutorProfile;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.exceptions.ResourceNotFoundException;
import mk.ukim.finki.tutorapp.repository.TutorProfileRepository;
import mk.ukim.finki.tutorapp.service.ProfileImageStorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import mk.ukim.finki.tutorapp.service.TutorProfileImageService;


@Service
@RequiredArgsConstructor
public class TutorProfileImageServiceImpl implements TutorProfileImageService {

    private final TutorProfileRepository tutorProfileRepository;
    private final ProfileImageStorageService imageStorageService;

    @Override
    @Transactional
    public String upload(User user, MultipartFile file, String imageBaseUrl) {
        TutorProfile profile = tutorProfileRepository
                .findByUser_Id(user.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Tutor profile not found")
                );

        String previousImageUrl = profile.getProfileImageUrl();

        String storedFileName = imageStorageService.save(file);
        String imageUrl = imageBaseUrl + storedFileName;

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        deletePreviousImage(previousImageUrl, imageBaseUrl);
                    }

                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            imageStorageService.delete(storedFileName);
                        }
                    }
                }
        );

        profile.setProfileImageUrl(imageUrl);
        tutorProfileRepository.save(profile);

        return imageUrl;
    }

    private void deletePreviousImage(String previousImageUrl, String imageBaseUrl) {
        if (
                previousImageUrl == null ||
                        !previousImageUrl.startsWith(imageBaseUrl)
        ) {
            return;
        }

        String storedFileName = previousImageUrl.substring(
                imageBaseUrl.length()
        );

        if (storedFileName.matches("[a-f0-9-]{36}\\.(jpg|png)")) {
            imageStorageService.delete(storedFileName);
        }
    }
}
