package com.gulfshore.pms.integration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Sends nothing. Anyone can sign in to the public demo, so it must not be able to message real people. */
@Slf4j
@Component
public class MockMessageGateway implements MessageGateway {

    @Override
    public void sendEmail(String to, String subject, String body) {
        log.info("Mock email \"{}\" ({} characters), not really sent", subject, body.length());
    }

    @Override
    public void sendText(String to, String body) {
        log.info("Mock text message ({} characters), not really sent", body.length());
    }

    @Override
    public boolean simulated() {
        return true;
    }
}
