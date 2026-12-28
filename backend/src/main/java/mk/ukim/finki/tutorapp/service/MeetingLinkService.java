package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.Booking;

public interface MeetingLinkService {
    MeetingLink createMeetingLink(Booking booking);

    record MeetingLink(String url, String hostEmail) {
    }
}
