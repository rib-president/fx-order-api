package com.fxorder.order.repository;

import com.fxorder.config.QueryDslConfig;
import com.fxorder.order.dto.OrderListItemResponse;
import com.fxorder.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({QueryDslConfig.class, OrderService.class})
class OrderListQueryTest {

    private static final LocalDate DAY_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DAY_2 = LocalDate.of(2026, 12, 2);

    @Autowired
    private OrderService orderService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // 주문 시각은 저장할 때 자동으로 채워지므로, 지난 날짜의 주문은 SQL로 넣는다
    @BeforeEach
    void setUp() {
        insertOrder(1, "2026-11-30 23:59:59.999999");
        insertOrder(2, "2026-12-01 00:00:00");
        insertOrder(3, "2026-12-02 12:00:00");
        insertOrder(4, "2026-12-02 12:00:00");
        insertOrder(5, "2026-12-02 23:59:59.999999");
        insertOrder(6, "2026-12-03 00:00:00");
    }

    private void insertOrder(long id, String dateTime) {
        jdbcTemplate.update("""
                insert into order_history
                    (id, from_amount, from_currency, to_amount, to_currency, trade_rate, date_time)
                values (?, 1300, 'KRW', 1, 'USD', 1300, ?)
                """, id, dateTime);
    }

    private List<Long> ids(LocalDate from, LocalDate to, Integer limit) {
        return orderService.getOrderList(from, to, limit).stream().map(OrderListItemResponse::getId).toList();
    }

    @Test
    @DisplayName("조건이 없으면 전체 주문을 최신순으로 낸다")
    void withoutConditions() {
        assertThat(ids(null, null, null)).containsExactly(6L, 5L, 4L, 3L, 2L, 1L);
    }

    @Test
    @DisplayName("시작일 0시부터 종료일이 끝날 때까지의 주문을 낸다")
    void periodIncludesBothDays() {
        assertThat(ids(DAY_1, DAY_2, null)).containsExactly(5L, 4L, 3L, 2L);
        assertThat(ids(DAY_1, DAY_1, null)).containsExactly(2L);
    }

    @Test
    @DisplayName("시작일이나 종료일 하나만으로도 거른다")
    void oneSidedPeriod() {
        assertThat(ids(DAY_2, null, null)).containsExactly(6L, 5L, 4L, 3L);
        assertThat(ids(null, DAY_1, null)).containsExactly(2L, 1L);
    }

    @Test
    @DisplayName("건수 제한은 기간을 거른 뒤 최신순으로 적용하고, 시각이 같으면 id가 큰 주문이 먼저다")
    void limitAppliesAfterPeriod() {
        assertThat(ids(DAY_1, DAY_2, 2)).containsExactly(5L, 4L);
        assertThat(ids(null, null, 100)).hasSize(6);
    }
}
