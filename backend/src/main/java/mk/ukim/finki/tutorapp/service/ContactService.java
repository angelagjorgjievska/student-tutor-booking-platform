package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.dto.ContactMessageRequest;

public interface ContactService {

    void sendMessage(ContactMessageRequest request);
}