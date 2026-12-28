package com.fooddelivery.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configurable server-side monetary pricing policy for order checkout.
 * Never trusts client-supplied delivery fees, tax rates, or totals.
 */
@Component
@ConfigurationProperties(prefix = "app.order")
public class OrderPricingProperties {

    private String currency = "INR";
    private BigDecimal deliveryFee = new BigDecimal("40.00");
    private BigDecimal freeDeliveryThreshold = new BigDecimal("499.00");
    private BigDecimal taxRate = new BigDecimal("0.05");

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        if (currency != null && !currency.isBlank()) {
            this.currency = currency.trim();
        }
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public void setDeliveryFee(BigDecimal deliveryFee) {
        if (deliveryFee != null && deliveryFee.compareTo(BigDecimal.ZERO) >= 0) {
            this.deliveryFee = deliveryFee;
        }
    }

    public BigDecimal getFreeDeliveryThreshold() {
        return freeDeliveryThreshold;
    }

    public void setFreeDeliveryThreshold(BigDecimal freeDeliveryThreshold) {
        if (freeDeliveryThreshold != null && freeDeliveryThreshold.compareTo(BigDecimal.ZERO) >= 0) {
            this.freeDeliveryThreshold = freeDeliveryThreshold;
        }
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        if (taxRate != null && taxRate.compareTo(BigDecimal.ZERO) >= 0) {
            this.taxRate = taxRate;
        }
    }
}
