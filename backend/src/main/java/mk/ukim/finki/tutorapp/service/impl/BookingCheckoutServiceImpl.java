package mk.ukim.finki.tutorapp.service.impl;

import lombok.RequiredArgsConstructor;
import mk.ukim.finki.tutorapp.model.User;
import mk.ukim.finki.tutorapp.model.dto.BookingCheckoutRequest;
import mk.ukim.finki.tutorapp.model.dto.BookingResponse;
import mk.ukim.finki.tutorapp.service.BookingCheckoutService;
import mk.ukim.finki.tutorapp.service.BookingService;
import mk.ukim.finki.tutorapp.service.PaymentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookingCheckoutServiceImpl implements BookingCheckoutService {

    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final DemoPaymentProcessor demoPaymentProcessor;

    @Override
    @Transactional
    public BookingResponse checkout(
            User user,
            BookingCheckoutRequest request
    ) {
        String providerReference = demoPaymentProcessor.process(
                request.getPayment().getToken()
        );

        BookingResponse booking = bookingService.createBooking(
                user,
                request.getBooking()
        );

        paymentService.createPaidDemoPayment(
                user,
                booking.getId(),
                providerReference
        );

        return booking;
    }
}