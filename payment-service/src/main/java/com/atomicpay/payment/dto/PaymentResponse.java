package com.atomicpay.payment.dto;

import com.atomicpay.payment.entity.PaymentOrder;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentResponse(
        String paymentId,
        String status,
        Long amount,
        String currency,
        String description,
        CustomerDto customer,
        Map<String, Object> metadata,
        String externalReference,
        Instant processedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static PaymentResponse from(PaymentOrder order) {
        CustomerDto customer = null;
        if (order.getCustomerEmail() != null
                || order.getCustomerPhone() != null
                || order.getCustomerName() != null) {
            customer = new CustomerDto(
                    order.getCustomerEmail(),
                    order.getCustomerPhone(),
                    order.getCustomerName()
            );
        }
        return new PaymentResponse(
                order.getId(),
                order.getStatus().name(),
                order.getAmount(),
                order.getCurrency(),
                order.getDescription(),
                customer,
                order.getMetadata(),
                order.getExternalReference(),
                order.getProcessedAt(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
