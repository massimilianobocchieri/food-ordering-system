package com.food.ordering.system.domain.valueobject;

import com.food.ordering.system.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public class Money {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    private final BigDecimal amount;

    public Money(BigDecimal amount) {
        if (amount == null) {
            throw new DomainValidationException("Money amount cannot be null");
        }
        this.amount = setScale(amount);
    }

    public boolean isGreaterThanZero() {
        return amount.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isGreaterThan(Money money) {
        requireNonNullMoney(money, "Money to compare cannot be null");
        return amount.compareTo(money.getAmount()) > 0;
    }

    public Money add(Money money) {
        requireNonNullMoney(money, "Money to add cannot be null");
        return new Money(setScale(amount.add(money.getAmount())));
    }

    public Money subtract(Money money) {
        requireNonNullMoney(money, "Money to subtract cannot be null");
        return new Money(setScale(amount.subtract(money.getAmount())));
    }

    public Money multiply(int multiplier) {
        return new Money(setScale(amount.multiply(new BigDecimal(multiplier))));
    }

    public BigDecimal getAmount() {
        return amount;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Money money = (Money) o;
        return Objects.equals(amount, money.amount);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(amount);
    }

    private static void requireNonNullMoney(Money money, String message) {
        if (money == null) {
            throw new DomainValidationException(message);
        }
    }

    private static BigDecimal setScale(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_EVEN);
    }
}