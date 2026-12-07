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
        PaymentResult refused = refusal(cardToken);
        if (refused != null) {
            return refused;
        }
        String ref = "MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("Mock gateway approved {} {} ({})", amount, currency, ref);
        return new PaymentResult(true, ref, "Approved");
    }

    @Override
    public PaymentResult verify(String cardToken) {
        PaymentResult refused = refusal(cardToken);
        return refused != null ? refused : new PaymentResult(true, null, "Card verified");
    }

    /** tok_decline is declined, a missing token refused; any other token is a good card. */
    private static PaymentResult refusal(String cardToken) {
        if (cardToken == null || cardToken.isBlank()) {
            return new PaymentResult(false, null, "A card token is required");
        }
        if (cardToken.equals("tok_decline")) {
            return new PaymentResult(false, null, "Card declined by issuer");
        }
        return null;
    }
}
