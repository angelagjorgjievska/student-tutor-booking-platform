package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import org.springframework.web.multipart.MultipartFile;

public interface TutorProfileImageService {

    String upload(User user, MultipartFile file, String imageBaseUrl);
}