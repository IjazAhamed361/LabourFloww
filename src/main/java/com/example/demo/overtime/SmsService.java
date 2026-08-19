package com.example.demo.overtime;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * SMS service stub — pluggable for Twilio, AWS SNS, etc.
 *
 * Replace the log statement with the real SMS provider SDK call.
 * Interface can be extracted when integrating a real provider.
 */
@Slf4j
@Service
public class SmsService {

    public void sendSms(String phoneNumber, String message) {
        // STUB: Replace with actual SMS provider (Twilio, AWS SNS, etc.)
        // Example Twilio:
        //   Message.creator(new PhoneNumber("+91" + phoneNumber),
        //                   new PhoneNumber(TWILIO_FROM),
        //                   message).create();
        log.info("[SMS STUB] To: {} | Message: {}", phoneNumber, message);
    }
}
