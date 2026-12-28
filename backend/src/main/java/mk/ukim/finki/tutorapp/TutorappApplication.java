package mk.ukim.finki.tutorapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import mk.ukim.finki.tutorapp.config.GoogleMeetProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableConfigurationProperties(GoogleMeetProperties.class)
@EnableScheduling
public class TutorappApplication {

    public static void main(String[] args) {
        SpringApplication.run(TutorappApplication.class, args);
    }

}
