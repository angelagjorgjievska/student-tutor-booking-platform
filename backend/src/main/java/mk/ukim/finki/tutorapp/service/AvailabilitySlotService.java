package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.SlotRequest;
import mk.ukim.finki.tutorapp.model.dto.SlotResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorCalendarSlotResponse;
import mk.ukim.finki.tutorapp.model.dto.TutorSlotHistoryResponse;

import java.time.LocalDate;
import java.util.List;
import java.time.LocalDateTime;

public interface AvailabilitySlotService {
    SlotResponse createSlot(User user, SlotRequest request);
    List<SlotResponse> getAvailableSlots(Long tutorId);
    List<SlotResponse> getTutorCalendarSlots(Long tutorId, LocalDate from, LocalDate to);
    LocalDateTime holdSlot(User user, Long slotId);
    void releaseSlotHold(User user, Long slotId);
    void withdrawSlot(User user, Long slotId);
    List<TutorCalendarSlotResponse> getMyCalendarSlots(User user, LocalDate from, LocalDate to);
    List<TutorSlotHistoryResponse> getMySlotHistory(User user, Long slotId);
}
