package com.fxorder.order.controller;

import com.fxorder.config.advisor.ApiResponseAdvice;
import com.fxorder.enums.CurrencyCode;
import com.fxorder.order.dto.OrderRequest;
import com.fxorder.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    @Mock
    private OrderService orderService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new OrderController(orderService))
                .setControllerAdvice(new ApiResponseAdvice())
                .build();
    }

    private ResultActions order(String body) throws Exception {
        return mockMvc.perform(post("/order").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @ParameterizedTest
    @ValueSource(strings = {"XXX", "xxx", ""})
    @DisplayName("없는 통화 코드로 주문하면 400과 안내 문구로 거부하고 주문을 만들지 않는다")
    void unknownCurrencyIsRejected(String currency) throws Exception {
        order("{\"forexAmount\":1,\"fromCurrency\":\"KRW\",\"toCurrency\":\"" + currency + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("지원하지 않는 통화 코드입니다: " + currency));

        then(orderService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("주문의 통화 코드는 환율 조회와 같이 대소문자를 가리지 않는다")
    void currencyIsCaseInsensitive() throws Exception {
        order("{\"forexAmount\":1,\"fromCurrency\":\"krw\",\"toCurrency\":\"usd\"}")
                .andExpect(status().isOk());

        ArgumentCaptor<OrderRequest> request = ArgumentCaptor.forClass(OrderRequest.class);
        then(orderService).should().createOrder(request.capture());
        assertThat(request.getValue().getFromCurrency()).isEqualTo(CurrencyCode.KRW);
        assertThat(request.getValue().getToCurrency()).isEqualTo(CurrencyCode.USD);
    }

    @Test
    @DisplayName("통화 코드와 무관하게 읽을 수 없는 본문은 기존 응답(500)을 유지한다")
    void otherUnreadableBodyIsUnchanged() throws Exception {
        order("{\"forexAmount\":\"abc\",\"fromCurrency\":\"KRW\",\"toCurrency\":\"USD\"}")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."));
    }

    @Test
    @DisplayName("주문 목록의 기간과 건수를 날짜와 숫자로 읽어 넘긴다")
    void listParametersArePassed() throws Exception {
        mockMvc.perform(get("/order/list?from=2026-12-01&to=2026-12-15&limit=5")).andExpect(status().isOk());

        then(orderService).should().getOrderList(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15), 5);
    }

    @Test
    @DisplayName("주문 목록의 파라미터는 모두 생략할 수 있다")
    void listParametersAreOptional() throws Exception {
        mockMvc.perform(get("/order/list")).andExpect(status().isOk());

        then(orderService).should().getOrderList(null, null, null);
    }

    @ParameterizedTest
    @CsvSource({"from,abc", "from,2026-02-30", "to,20261215", "limit,abc", "limit,1.5"})
    @DisplayName("주문 목록의 파라미터 형식이 틀리면 400과 파라미터 이름으로 거부한다")
    void malformedListParameterIsRejected(String name, String value) throws Exception {
        mockMvc.perform(get("/order/list").param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("요청 값의 형식이 올바르지 않습니다: " + name));

        then(orderService).shouldHaveNoInteractions();
    }
}
