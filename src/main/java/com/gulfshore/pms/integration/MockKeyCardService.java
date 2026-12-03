package com.gulfshore.pms.integration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDate;

@Slf4j
@Component
public class MockKeyCardService implements KeyCardService {

    private final SecureRandom random = new SecureRandom();

    @Override
    public String issueKey(String roomNumber, LocalDate validUntil) {
        String code = "KEY-" + roomNumber + "-" + (100000 + random.nextInt(900000));
        log.info("Key card issued for room {} valid until {}", roomNumber, validUntil);
        return code;
    }
}
