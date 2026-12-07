package com.gulfshore.pms.integration;

import java.math.BigDecimal;

public interface PaymentGateway {
    PaymentResult charge(BigDecimal amount, String currency, String cardToken);

    /** Checks a card without charging it, e.g. to guarantee an online booking. */
    PaymentResult verify(String cardToken);
}
