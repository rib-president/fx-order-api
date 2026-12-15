package com.fxorder.order.service;

import com.fxorder.balance.entity.Balance;
import com.fxorder.balance.repository.BalanceRepository;
import com.fxorder.enums.CurrencyCode;
import com.fxorder.exchangerate.entity.ExchangeRateHistory;
import com.fxorder.exchangerate.repository.ExchangeRateHistoryRepository;
import com.fxorder.order.dto.OrderRequest;
import com.fxorder.order.dto.OrderResponse;
import com.fxorder.order.entity.OrderHistory;
import com.fxorder.order.repository.OrderHistoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderHistoryRepository orderHistoryRepository;

    @Mock
    private ExchangeRateHistoryRepository exchangeRateHistoryRepository;

    @Mock
    private BalanceRepository balanceRepository;

    @InjectMocks
    private OrderService orderService;

    private void givenRate(CurrencyCode currency, String baseRate, String buyRate, String sellRate) {
        given(exchangeRateHistoryRepository.findFirstByCurrencyCodeOrderByDateTimeDesc(currency))
                .willReturn(Optional.of(ExchangeRateHistory.builder()
                        .currencyCode(currency)
                        .baseRate(new BigDecimal(baseRate))
                        .buyRate(new BigDecimal(buyRate))
                        .sellRate(new BigDecimal(sellRate))
                        .build()));
    }

    private Balance givenBalance(CurrencyCode currency, String amount) {
        Balance balance = Balance.builder()
                .currencyCode(currency)
                .amount(new BigDecimal(amount))
                .build();
        given(balanceRepository.findWithLockByCurrencyCode(currency)).willReturn(Optional.of(balance));
        return balance;
    }

    private void givenOrderSaveReturnsArgument() {
        given(orderHistoryRepository.save(any(OrderHistory.class))).willAnswer(call -> call.getArgument(0));
    }

    private void givenOrderSaveAssignsId(Long id) {
        given(orderHistoryRepository.save(any(OrderHistory.class))).willAnswer(call -> {
            OrderHistory order = call.getArgument(0);
            ReflectionTestUtils.setField(order, "id", id);
            return order;
        });
    }

    @Test
    @DisplayName("JPY 매수: 환율이 100엔당이므로 1000 JPY는 9975원이 청구된다")
    void buyJpyDividesByUnit() {
        givenRate(CurrencyCode.JPY, "950.00", "997.50", "902.50");
        Balance krw = givenBalance(CurrencyCode.KRW, "1000000");
        Balance jpy = givenBalance(CurrencyCode.JPY, "0");
        givenOrderSaveReturnsArgument();

        OrderResponse response = orderService.createOrder(
                new OrderRequest(new BigDecimal("1000"), CurrencyCode.KRW, CurrencyCode.JPY));

        assertThat(response.getFromAmount()).isEqualByComparingTo("9975");
        assertThat(response.getToAmount()).isEqualByComparingTo("1000");
        assertThat(krw.getAmount()).isEqualByComparingTo("990025");
        assertThat(jpy.getAmount()).isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("JPY 매도: 1000 JPY를 팔면 9025원을 받는다")
    void sellJpyDividesByUnit() {
        givenRate(CurrencyCode.JPY, "950.00", "997.50", "902.50");
        Balance jpy = givenBalance(CurrencyCode.JPY, "5000");
        Balance krw = givenBalance(CurrencyCode.KRW, "0");
        givenOrderSaveReturnsArgument();

        OrderResponse response = orderService.createOrder(
                new OrderRequest(new BigDecimal("1000"), CurrencyCode.JPY, CurrencyCode.KRW));

        assertThat(response.getFromAmount()).isEqualByComparingTo("1000");
        assertThat(response.getToAmount()).isEqualByComparingTo("9025");
        assertThat(jpy.getAmount()).isEqualByComparingTo("4000");
        assertThat(krw.getAmount()).isEqualByComparingTo("9025");
    }

    @Test
    @DisplayName("KRW -> KRW 같은 통화 주문은 거부된다")
    void rejectsSameCurrencyKrwOrder() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(new BigDecimal("1000"), CurrencyCode.KRW, CurrencyCode.KRW)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("같은 통화");

        then(exchangeRateHistoryRepository).shouldHaveNoInteractions();
        then(balanceRepository).shouldHaveNoInteractions();
        then(orderHistoryRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("통화를 보내지 않으면 통화가 필수라는 사유로 거부된다")
    void rejectsMissingCurrency() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(new BigDecimal("1000"), null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("통화는 필수");
    }

    @Test
    @DisplayName("주문 수량을 보내지 않으면 수량이 필수라는 사유로 거부된다")
    void rejectsMissingForexAmount() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(null, CurrencyCode.KRW, CurrencyCode.USD)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("수량은 필수");

        then(exchangeRateHistoryRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("USD -> USD 같은 통화 주문도 거부된다")
    void rejectsSameCurrencyForeignOrder() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(new BigDecimal("100"), CurrencyCode.USD, CurrencyCode.USD)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("같은 통화");
    }

    @Test
    @DisplayName("USD 매수: 단위가 1인 통화는 환산이 그대로다")
    void buyUsdKeepsRateAsIs() {
        givenRate(CurrencyCode.USD, "1300.00", "1365.00", "1235.00");
        Balance krw = givenBalance(CurrencyCode.KRW, "1000000");
        Balance usd = givenBalance(CurrencyCode.USD, "0");
        givenOrderSaveReturnsArgument();

        OrderResponse response = orderService.createOrder(
                new OrderRequest(new BigDecimal("100"), CurrencyCode.KRW, CurrencyCode.USD));

        assertThat(response.getFromAmount()).isEqualByComparingTo("136500");
        assertThat(response.getToAmount()).isEqualByComparingTo("100");
        assertThat(krw.getAmount()).isEqualByComparingTo("863500");
        assertThat(usd.getAmount()).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("주문 수량이 0이면 거부되고 DB를 읽거나 쓰지 않는다")
    void rejectsZeroForexAmount() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(BigDecimal.ZERO, CurrencyCode.KRW, CurrencyCode.USD)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("주문 수량은 0보다 커야 합니다");

        then(exchangeRateHistoryRepository).shouldHaveNoInteractions();
        then(balanceRepository).shouldHaveNoInteractions();
        then(orderHistoryRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("소수점이 붙은 0(0.00)도 0으로 보고 거부된다")
    void rejectsZeroForexAmountWithScale() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(new BigDecimal("0.00"), CurrencyCode.KRW, CurrencyCode.USD)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("주문 수량은 0보다 커야 합니다");

        then(exchangeRateHistoryRepository).shouldHaveNoInteractions();
        then(balanceRepository).shouldHaveNoInteractions();
        then(orderHistoryRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("주문 수량이 음수면 거부된다. 통과하면 두 잔고가 반대로 움직인다")
    void rejectsNegativeForexAmount() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(new BigDecimal("-1000"), CurrencyCode.KRW, CurrencyCode.USD)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("주문 수량은 0보다 커야 합니다");

        then(exchangeRateHistoryRepository).shouldHaveNoInteractions();
        then(balanceRepository).shouldHaveNoInteractions();
        then(orderHistoryRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("음수 매도 주문도 거부된다")
    void rejectsNegativeForexAmountOnSell() {
        assertThatThrownBy(() -> orderService.createOrder(
                new OrderRequest(new BigDecimal("-50"), CurrencyCode.USD, CurrencyCode.KRW)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("주문 수량은 0보다 커야 합니다");

        then(exchangeRateHistoryRepository).shouldHaveNoInteractions();
        then(balanceRepository).shouldHaveNoInteractions();
        then(orderHistoryRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("환산액이 절사로 0원이 되는 소액 매수는 그대로 성공한다. 엔티티 가드가 0을 막지 않아야 한다")
    void buyTinyAmountRoundingToZeroStillSucceeds() {
        givenRate(CurrencyCode.USD, "1300.00", "1365.00", "1235.00");
        Balance krw = givenBalance(CurrencyCode.KRW, "1000000");
        Balance usd = givenBalance(CurrencyCode.USD, "1000");
        givenOrderSaveReturnsArgument();

        OrderResponse response = orderService.createOrder(
                new OrderRequest(new BigDecimal("0.0001"), CurrencyCode.KRW, CurrencyCode.USD));

        assertThat(response.getFromAmount()).isEqualByComparingTo("0");
        assertThat(response.getToAmount()).isEqualByComparingTo("0.0001");
        assertThat(krw.getAmount()).isEqualByComparingTo("1000000");
        assertThat(usd.getAmount()).isEqualByComparingTo("1000.0001");
    }

    @Test
    @DisplayName("주문 응답의 orderId는 저장된 주문의 id다")
    void responseContainsSavedOrderId() {
        givenRate(CurrencyCode.USD, "1300.00", "1365.00", "1235.00");
        givenBalance(CurrencyCode.KRW, "1000000");
        givenBalance(CurrencyCode.USD, "0");
        givenOrderSaveAssignsId(12L);

        OrderResponse response = orderService.createOrder(
                new OrderRequest(new BigDecimal("100"), CurrencyCode.KRW, CurrencyCode.USD));

        assertThat(response.getOrderId()).isEqualTo(12L);
    }

    @Test
    @DisplayName("조회 시작일이 종료일보다 늦으면 거부하고 조회하지 않는다")
    void reversedPeriodIsRejected() {
        assertThatThrownBy(() -> orderService.getOrderList(
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("조회 시작일은 종료일보다 늦을 수 없습니다.");

        then(orderHistoryRepository).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("조회 건수가 0 이하면 거부하고 조회하지 않는다")
    void nonPositiveLimitIsRejected(int limit) {
        assertThatThrownBy(() -> orderService.getOrderList(null, null, limit))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("조회 건수는 0보다 커야 합니다.");

        then(orderHistoryRepository).shouldHaveNoInteractions();
    }
}
