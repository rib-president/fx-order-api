package com.fxorder.exchangerate.service;

import com.fxorder.enums.CurrencyCode;
import com.fxorder.exchangerate.dto.ExchangeRateDto;
import com.fxorder.exchangerate.dto.ExchangeRateLatestResponse;
import com.fxorder.exchangerate.entity.ExchangeRateHistory;
import com.fxorder.exchangerate.repository.ExchangeRateHistoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class ExchangeRateServiceTest {

    @Mock
    private ExchangeRateHistoryRepository exchangeRateHistoryRepository;

    @InjectMocks
    private ExchangeRateService exchangeRateService;

    private ExchangeRateHistory rate(CurrencyCode currency, String baseRate) {
        return ExchangeRateHistory.builder()
                .currencyCode(currency)
                .baseRate(new BigDecimal(baseRate))
                .buyRate(new BigDecimal(baseRate))
                .sellRate(new BigDecimal(baseRate))
                .build();
    }

    @Test
    @DisplayName("환율 목록에 기준 통화 KRW 행은 넣지 않는다")
    void latestRatesExcludeKrw() {
        given(exchangeRateHistoryRepository.findLatest())
                .willReturn(List.of(rate(CurrencyCode.USD, "1400.00"), rate(CurrencyCode.KRW, "1.00")));

        ExchangeRateLatestResponse response = exchangeRateService.getLatestRates();

        assertThat(response.getExchangeRateList())
                .extracting(ExchangeRateDto::getCurrency)
                .containsExactly("USD");
    }

    @Test
    @DisplayName("환율 행이 없는 통화를 조회하면 통화 코드가 든 안내 문구로 거부한다")
    void currencyWithoutRateIsRejected() {
        given(exchangeRateHistoryRepository.findFirstByCurrencyCodeOrderByDateTimeDesc(CurrencyCode.EUR))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> exchangeRateService.getLatestRateByCurrency("eur"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("아래 통화에 대한 환율 정보가 없습니다 EUR");
    }

    @ParameterizedTest
    @ValueSource(strings = {"XXX", "xxx", " "})
    @DisplayName("없는 통화 코드로 조회하면 자바 내부 메시지 대신 안내 문구로 거부한다")
    void unknownCurrencyIsRejectedWithoutInternalMessage(String currency) {
        assertThatThrownBy(() -> exchangeRateService.getLatestRateByCurrency(currency))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("지원하지 않는 통화 코드입니다: " + currency);
    }
}
