package mk.ukim.finki.tutorapp.service;

import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.BookingCheckoutRequest;
import mk.ukim.finki.tutorapp.model.dto.BookingResponse;

public interface BookingCheckoutService {

    BookingResponse checkout(User user, BookingCheckoutRequest request);
}