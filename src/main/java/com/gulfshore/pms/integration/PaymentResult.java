package com.gulfshore.pms.integration;

public record PaymentResult(boolean approved, String transactionRef, String message) {
}
