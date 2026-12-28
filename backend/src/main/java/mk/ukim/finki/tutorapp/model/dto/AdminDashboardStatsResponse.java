package mk.ukim.finki.tutorapp.model.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AdminDashboardStatsResponse {

    private long studentCount;
    private long tutorCount;
    private long pendingSubjectCount;
    private long openIssueCount;
}