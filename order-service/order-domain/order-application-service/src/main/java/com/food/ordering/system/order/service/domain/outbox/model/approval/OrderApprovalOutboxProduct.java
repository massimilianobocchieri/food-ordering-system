package com.food.ordering.system.order.service.domain.outbox.model.approval;

import com.food.ordering.system.domain.valueobject.ProductId;

import java.util.Objects;

public record OrderApprovalOutboxProduct(
        ProductId productId,
        int quantity
) {
    public OrderApprovalOutboxProduct {
        Objects.requireNonNull(productId, "productId must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be greater than zero");
        }
    }
}