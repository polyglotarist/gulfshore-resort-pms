package com.gulfshore.pms.integration;

import java.math.BigDecimal;

public interface PaymentGateway {
    PaymentResult charge(BigDecimal amount, String currency, String cardToken);
}
