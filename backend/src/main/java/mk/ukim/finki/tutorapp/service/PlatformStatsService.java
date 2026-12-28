package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.dto.PlatformStatsResponse;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.AdminDashboardStatsResponse;

public interface PlatformStatsService {
    PlatformStatsResponse getStats();
    AdminDashboardStatsResponse getAdminStats(User user);
}
