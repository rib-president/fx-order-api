package com.fxorder.balance.entity;

import com.fxorder.enums.CurrencyCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "balance")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Balance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency_code", nullable = false, unique = true, length = 3)
    private CurrencyCode currencyCode;

    @Column(name = "amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Builder
    public Balance(CurrencyCode currencyCode, BigDecimal amount) {
        this.currencyCode = currencyCode;
        this.amount = amount != null ? amount : BigDecimal.ZERO;
    }

    public void deductAmount(BigDecimal deduct) {
        requireNotNegative(deduct, "차감 금액");

        if (this.amount.compareTo(deduct) < 0) {
            throw new IllegalArgumentException("잔고가 부족합니다: " + this.currencyCode);
        }
        this.amount = this.amount.subtract(deduct);
    }

    public void addAmount(BigDecimal addition) {
        requireNotNegative(addition, "가산 금액");

        this.amount = this.amount.add(addition);
    }

    /**
     * 음수가 들어오면 잔고가 반대로 움직인다. 차감은 잔고 부족 가드가
     * amount.compareTo(deduct) < 0이어서 음수를 통과시키고 subtract(음수)로 잔고가 늘고,
     * 가산은 add(음수)로 잔고가 줄어든다. 호출처가 아니라 여기서 막는다.
     */
    private void requireNotNegative(BigDecimal value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + "은 필수입니다: " + this.currencyCode);
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(name + "은 음수일 수 없습니다: " + this.currencyCode);
        }
    }
}