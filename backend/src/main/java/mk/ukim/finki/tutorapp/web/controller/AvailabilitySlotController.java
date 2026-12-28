package mk.ukim.finki.tutorapp.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.*;
import mk.ukim.finki.tutorapp.service.AvailabilitySlotService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/slots")
@RequiredArgsConstructor
public class AvailabilitySlotController {
    private final AvailabilitySlotService slotService;

    @PostMapping
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<SlotResponse> createSlot(@AuthenticationPrincipal(expression = "user") User user,
                                                   @Valid @RequestBody SlotRequest request){
        return ResponseEntity.status(201).body(slotService.createSlot(user, request));
    }

    @PostMapping("/{slotId}/hold")
    @PreAuthorize("hasRole('STUDENT')")
    public SlotHoldResponse holdSlot(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long slotId
    ) {
        LocalDateTime heldUntil = slotService.holdSlot(user, slotId);

        return SlotHoldResponse.builder()
                .slotId(slotId)
                .heldUntil(heldUntil)
                .build();
    }

    @DeleteMapping("/{slotId}/hold")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> releaseSlotHold(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long slotId
    ) {
        slotService.releaseSlotHold(user, slotId);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tutor/{tutorId}")
    public List<SlotResponse> getSlots(@PathVariable Long tutorId){
        return slotService.getAvailableSlots(tutorId);
    }

    @GetMapping("/tutor/{tutorId}/calendar")
    public List<SlotResponse> getTutorCalendarSlots(@PathVariable Long tutorId,
                                                    @RequestParam LocalDate from,
                                                    @RequestParam LocalDate to) {
        return slotService.getTutorCalendarSlots(tutorId, from, to);
    }

    @DeleteMapping("/{slotId}")
    @PreAuthorize("hasRole('TUTOR')")
    public ResponseEntity<Void> withdrawSlot(
            @AuthenticationPrincipal(expression = "user") User user,
            @PathVariable Long slotId
    ) {
        slotService.withdrawSlot(user, slotId);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/calendar")
    @PreAuthorize("hasRole('TUTOR')")
    public List<TutorCalendarSlotResponse> getMyCalendarSlots(
            @AuthenticationPrincipal(expression = "user") User user,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to
    ) {
        return slotService.getMyCalendarSlots(user, from, to);
    }

    @GetMapping("/{slotId}/history")
    @PreAuthorize("hasRole('TUTOR')")
    public List<TutorSlotHistoryResponse> getMySlotHistory(@AuthenticationPrincipal(expression = "user") User user,
                                                           @PathVariable Long slotId) {
        return slotService.getMySlotHistory(user, slotId);
    }
}
