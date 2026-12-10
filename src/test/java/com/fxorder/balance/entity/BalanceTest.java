package com.fxorder.balance.entity;

import com.fxorder.enums.CurrencyCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BalanceTest {

    private Balance balance(String amount) {
        return Balance.builder()
                .currencyCode(CurrencyCode.KRW)
                .amount(new BigDecimal(amount))
                .build();
    }

    @Test
    @DisplayName("음수 차감은 거부된다. 통과하면 잔고가 줄지 않고 늘어난다")
    void deductRejectsNegative() {
        Balance krw = balance("1000");

        assertThatThrownBy(() -> krw.deductAmount(new BigDecimal("-500")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("차감 금액은 음수일 수 없습니다");

        assertThat(krw.getAmount()).isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("음수 가산은 거부된다. 통과하면 잔고가 줄어든다")
    void addRejectsNegative() {
        Balance krw = balance("1000");

        assertThatThrownBy(() -> krw.addAmount(new BigDecimal("-500")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("가산 금액은 음수일 수 없습니다");

        assertThat(krw.getAmount()).isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("null 차감과 null 가산은 필수 사유로 거부된다")
    void rejectsNull() {
        Balance krw = balance("1000");

        assertThatThrownBy(() -> krw.deductAmount(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("차감 금액은 필수입니다");
        assertThatThrownBy(() -> krw.addAmount(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("가산 금액은 필수입니다");

        assertThat(krw.getAmount()).isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("0 차감과 0 가산은 그대로 허용된다. 환율 절사로 0이 들어올 수 있다")
    void allowsZero() {
        Balance krw = balance("1000");

        krw.deductAmount(BigDecimal.ZERO);
        assertThat(krw.getAmount()).isEqualByComparingTo("1000");

        krw.addAmount(new BigDecimal("0.00"));
        assertThat(krw.getAmount()).isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("정상 차감과 정상 가산은 그대로 동작한다")
    void normalDeductAndAdd() {
        Balance krw = balance("1000");

        krw.deductAmount(new BigDecimal("300"));
        assertThat(krw.getAmount()).isEqualByComparingTo("700");

        krw.addAmount(new BigDecimal("50.25"));
        assertThat(krw.getAmount()).isEqualByComparingTo("750.25");
    }

    @Test
    @DisplayName("잔고보다 큰 차감은 기존대로 잔고 부족으로 거부된다")
    void deductRejectsInsufficient() {
        Balance krw = balance("1000");

        assertThatThrownBy(() -> krw.deductAmount(new BigDecimal("1000.01")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("잔고가 부족합니다");

        assertThat(krw.getAmount()).isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("잔고 전액 차감은 허용되고 0이 된다")
    void deductAllowsExactAmount() {
        Balance krw = balance("1000");

        krw.deductAmount(new BigDecimal("1000"));

        assertThat(krw.getAmount()).isEqualByComparingTo("0");
    }
}
