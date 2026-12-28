package mk.ukim.finki.tutorapp.service.impl;

import mk.ukim.finki.tutorapp.model.exceptions.BadRequestException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class DemoPaymentProcessor {

    public String process(String token) {
        if ("demo-declined".equals(token)) {
            throw new BadRequestException("Demo payment was declined");
        }

        if (!"demo-approved".equals(token)) {
            throw new BadRequestException("Invalid demo payment token");
        }

        return "demo-" + UUID.randomUUID();
    }
}