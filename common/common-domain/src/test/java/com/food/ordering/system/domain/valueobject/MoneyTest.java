package com.food.ordering.system.domain.valueobject;

import com.food.ordering.system.domain.exception.DomainValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {

    private static final Money ZERO_SCALE_TWO = new Money(new BigDecimal("0.00"));
    private static final Money TEN_POINT_FIFTY = new Money(new BigDecimal("10.50"));
    private static final Money TWENTY_FIVE = new Money(new BigDecimal("25.00"));

    @Test
    void shouldRejectNullAmountOnConstruction() {
        assertThrows(DomainValidationException.class, () -> new Money(null));
    }

    @Test
    void shouldRejectNullArgumentInOperationsAndComparisons() {
        assertAll(
                () -> assertThrows(DomainValidationException.class, () -> TEN_POINT_FIFTY.isGreaterThan(null)),
                () -> assertThrows(DomainValidationException.class, () -> TEN_POINT_FIFTY.add(null)),
                () -> assertThrows(DomainValidationException.class, () -> TEN_POINT_FIFTY.subtract(null))
        );
    }

    @Test
    void shouldReturnTrueWhenAmountIsGreaterThanZero() {
        Money smallestPositive = new Money(new BigDecimal("0.01"));

        assertTrue(smallestPositive.isGreaterThanZero());
    }

    @Test
    void shouldReturnFalseWhenAmountIsZeroOrNegative() {
        Money negative = new Money(new BigDecimal("-10.00"));

        assertAll(
                () -> assertFalse(Money.ZERO.isGreaterThanZero()),
                () -> assertFalse(ZERO_SCALE_TWO.isGreaterThanZero()),
                () -> assertFalse(negative.isGreaterThanZero())
        );
    }

    @Test
    void shouldCompareGreaterThanAcrossDifferentScales() {
        Money tenPointFiveScaleOne = new Money(new BigDecimal("10.5"));
        Money tenPointFortyNine = new Money(new BigDecimal("10.49"));

        assertAll(
                () -> assertTrue(tenPointFiveScaleOne.isGreaterThan(tenPointFortyNine)),
                () -> assertFalse(tenPointFortyNine.isGreaterThan(tenPointFiveScaleOne)),
                () -> assertFalse(tenPointFiveScaleOne.isGreaterThan(TEN_POINT_FIFTY)),
                () -> assertFalse(TEN_POINT_FIFTY.isGreaterThan(tenPointFiveScaleOne))
        );
    }

    @Test
    void shouldAddAmountsAndRoundWithHalfEvenScaleTwo() {
        Money first = new Money(new BigDecimal("10.004"));
        Money second = new Money(new BigDecimal("5.001"));

        Money result = first.add(second);

        assertEquals(new Money(new BigDecimal("15.00")), result);
    }

    @Test
    void shouldApplyBankersRoundingHalfEvenOnConstruction() {
        assertAll(
                () -> assertRoundsHalfEvenOnConstructionTo("1.00", "1.005"),
                () -> assertRoundsHalfEvenOnConstructionTo("1.02", "1.015")
        );
    }

    @Test
    void shouldSubtractAmountsCorrectly() {
        Money initial = new Money(new BigDecimal("20.50"));
        Money deduction = new Money(new BigDecimal("7.25"));

        Money result = initial.subtract(deduction);

        assertEquals(new Money(new BigDecimal("13.25")), result);
    }

    @Test
    void shouldMultiplyAmountByIntegerMultiplier() {
        Money unitPrice = new Money(new BigDecimal("12.35"));

        Money total = unitPrice.multiply(3);

        assertEquals(new Money(new BigDecimal("37.05")), total);
    }

    @Test
    void shouldHandleZeroIdentityAndCanonicalScaleTwo() {
        Money constructedZero = new Money(new BigDecimal("0.00"));
        Money normalizedZero = Money.ZERO.add(Money.ZERO);

        assertAll(
                () -> assertEquals(Money.ZERO, constructedZero),
                () -> assertEquals(Money.ZERO.hashCode(), constructedZero.hashCode()),
                () -> assertEquals(Money.ZERO, normalizedZero),
                () -> assertEquals(TEN_POINT_FIFTY, TEN_POINT_FIFTY.add(Money.ZERO)),
                () -> assertEquals(TEN_POINT_FIFTY, TEN_POINT_FIFTY.subtract(Money.ZERO)),
                () -> assertEquals(Money.ZERO, TEN_POINT_FIFTY.multiply(0))
        );
    }

    @Test
    void shouldTreatDifferentScalesOfSameNumericValueAsEqualValueObjects() {
        Money twentyFiveScaleZero = new Money(new BigDecimal("25"));
        Money twentyFiveScaleOne = new Money(new BigDecimal("25.0"));
        Money twentyFiveScaleTwo = new Money(new BigDecimal("25.00"));

        assertAll(
                () -> assertEquals(TWENTY_FIVE, twentyFiveScaleZero),
                () -> assertEquals(TWENTY_FIVE, twentyFiveScaleOne),
                () -> assertEquals(TWENTY_FIVE, twentyFiveScaleTwo),
                () -> assertEquals(TWENTY_FIVE.hashCode(), twentyFiveScaleZero.hashCode()),
                () -> assertEquals(TWENTY_FIVE.hashCode(), twentyFiveScaleOne.hashCode())
        );
    }

    private void assertRoundsHalfEvenOnConstructionTo(String expected, String rawInput) {
        Money actual = new Money(new BigDecimal(rawInput));
        assertEquals(new Money(new BigDecimal(expected)), actual);
    }
}