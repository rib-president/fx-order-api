package com.fxorder.order.repository;

import com.fxorder.order.entity.OrderHistory;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface OrderHistoryRepository extends JpaRepository<OrderHistory, Long> {
    // 시각이 같은 주문은 id로 순서를 고정해, 건수를 제한해도 같은 요청이 같은 주문을 낸다
    @Query("""
            select o from OrderHistory o
            where (:from is null or o.dateTime >= :from)
              and (:toExclusive is null or o.dateTime < :toExclusive)
            order by o.dateTime desc, o.id desc
            """)
    List<OrderHistory> findByPeriod(@Param("from") LocalDateTime from,
                                    @Param("toExclusive") LocalDateTime toExclusive,
                                    Limit limit);
}