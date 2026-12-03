package com.gulfshore.pms.integration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Component
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public PaymentResult charge(BigDecimal amount, String currency, String cardToken) {
        if (cardToken == null || cardToken.isBlank()) {
            return new PaymentResult(false, null, "A card token is required");
        }
        if (cardToken.equals("tok_decline")) {
            return new PaymentResult(false, null, "Card declined by issuer");
        }
        String ref = "MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("Mock gateway approved {} {} ({})", amount, currency, ref);
        return new PaymentResult(true, ref, "Approved");
    }
}
