package com.gulfshore.pms.unit;

import com.gulfshore.pms.integration.MockPaymentGateway;
import com.gulfshore.pms.integration.PaymentResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MockPaymentGatewayTest {

    private final MockPaymentGateway gateway = new MockPaymentGateway();

    @Test
    void tokVisa_isApprovedWithAMockReference() {
        PaymentResult result = gateway.charge(new BigDecimal("53.52"), "USD", "tok_visa");

        assertThat(result.approved()).isTrue();
        assertThat(result.transactionRef()).startsWith("MOCK-").hasSize(13);
    }

    @Test
    void tokDecline_isDeclined() {
        PaymentResult result = gateway.charge(BigDecimal.TEN, "USD", "tok_decline");

        assertThat(result.approved()).isFalse();
        assertThat(result.message()).isEqualTo("Card declined by issuer");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void missingToken_isDeclined(String token) {
        PaymentResult result = gateway.charge(BigDecimal.TEN, "USD", token);

        assertThat(result.approved()).isFalse();
        assertThat(result.message()).contains("card token is required");
    }

    @Test
    void verify_checksTheCardWithoutAReference() {
        assertThat(gateway.verify("tok_visa").approved()).isTrue();
        assertThat(gateway.verify("tok_visa").transactionRef()).isNull();
        assertThat(gateway.verify("tok_decline").message()).isEqualTo("Card declined by issuer");
        assertThat(gateway.verify(" ").approved()).isFalse();
    }
}
