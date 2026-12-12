package com.food.ordering.system.order.service.domain.entity;

import com.food.ordering.system.domain.entity.BaseEntity;
import com.food.ordering.system.domain.valueobject.Money;
import com.food.ordering.system.domain.valueobject.ProductId;

import java.util.Objects;

public class Product extends BaseEntity<ProductId> {
    private String name;
    private Money price;

    public Product(ProductId productId, String name, Money price) {
        super.setId(Objects.requireNonNull(productId, "ProductId cannot be null"));
        this.name = Objects.requireNonNull(name, "Product name cannot be null");
        this.price = Objects.requireNonNull(price, "Product price cannot be null");
    }

    public Product(ProductId productId) {
        super.setId(Objects.requireNonNull(productId, "ProductId cannot be null"));
    }

    public String getName() {
        return name;
    }

    public Money getPrice() {
        return price;
    }

    public void updateWithConfirmedNameAndPrice(String name, Money price) {
        this.name = Objects.requireNonNull(name, "Confirmed product name cannot be null");
        this.price = Objects.requireNonNull(price, "Confirmed product price cannot be null");
    }
}