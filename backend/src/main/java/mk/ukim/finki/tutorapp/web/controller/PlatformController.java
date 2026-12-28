package mk.ukim.finki.tutorapp.web.controller;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.dto.PlatformStatsResponse;
import mk.ukim.finki.tutorapp.service.PlatformStatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.AdminDashboardStatsResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api/platform")
@RequiredArgsConstructor
public class PlatformController {

    private final PlatformStatsService platformStatsService;

    @GetMapping("/stats")
    public PlatformStatsResponse getStats() {
        return platformStatsService.getStats();
    }

    @GetMapping("/admin-stats")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminDashboardStatsResponse getAdminStats(@AuthenticationPrincipal(expression = "user") User user) {
        return platformStatsService.getAdminStats(user);
    }
}
