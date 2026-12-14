package com.fxorder.exchangerate.service;

import com.fxorder.exchangerate.dto.ExchangeRateDetailResponse;
import com.fxorder.exchangerate.dto.ExchangeRateDto;
import com.fxorder.exchangerate.dto.ExchangeRateLatestResponse;
import com.fxorder.exchangerate.entity.ExchangeRateHistory;
import com.fxorder.enums.CurrencyCode;
import com.fxorder.exchangerate.repository.ExchangeRateHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ExchangeRateService {

    private final ExchangeRateHistoryRepository exchangeRateHistoryRepository;

    @Transactional(readOnly = true)
    public ExchangeRateLatestResponse getLatestRates() {
        List<ExchangeRateHistory> latest = exchangeRateHistoryRepository.findLatest();

        List<ExchangeRateDto> dtos = latest.stream()
                .filter(e -> e.getCurrencyCode() != CurrencyCode.KRW)
                .map(e -> new ExchangeRateDto(
                        e.getCurrencyCode().name(),
                        e.getBuyRate(),
                        e.getBaseRate(),
                        e.getSellRate(),
                        e.getDateTime()))
                .toList();

        return new ExchangeRateLatestResponse(dtos);
    }

    @Transactional(readOnly = true)
    public ExchangeRateDetailResponse getLatestRateByCurrency(String currency) {
        CurrencyCode currencyCode = parseCurrencyCode(currency);
        ExchangeRateHistory history = exchangeRateHistoryRepository
                .findFirstByCurrencyCodeOrderByDateTimeDesc(currencyCode)
                .orElseThrow(() -> new IllegalArgumentException("아래 통화에 대한 환율 정보가 없습니다 " + currencyCode));

        return new ExchangeRateDetailResponse(
                history.getCurrencyCode().name(),
                history.getBuyRate(),
                history.getBaseRate(),
                history.getSellRate(),
                history.getDateTime()
        );
    }

    private CurrencyCode parseCurrencyCode(String currency) {
        try {
            return CurrencyCode.valueOf(currency.toUpperCase());
        } catch (IllegalArgumentException e) {
            // valueOf의 메시지에는 클래스 경로가 들어 있어 응답으로 내보내지 않는다
            throw new IllegalArgumentException("지원하지 않는 통화 코드입니다: " + currency);
        }
    }
}
