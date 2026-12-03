package com.gulfshore.pms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "app.billing")
public record BillingProperties(BigDecimal taxRate, String currency) {
}
