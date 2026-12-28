package mk.ukim.finki.tutorapp.web.controller;

import mk.ukim.finki.tutorapp.TutorappApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TutorappApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityHttpTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void bookingsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tutorSearchIsPublic() throws Exception {
        mockMvc.perform(get("/api/tutors").param("search", "dara"))
                .andExpect(status().isOk());
    }

    @Test
    void featuredTutorsArePublic() throws Exception {
        mockMvc.perform(get("/api/tutors/featured"))
                .andExpect(status().isOk());
    }

    @Test
    void platformStatsArePublic() throws Exception {
        mockMvc.perform(get("/api/platform/stats"))
                .andExpect(status().isOk());
    }
}
