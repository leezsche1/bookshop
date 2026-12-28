package com.example.order.service;

import com.example.order.domain.Order;
import com.example.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderCancelScheduler {

    private final OrderService orderService;
    private final OrderRepository orderRepository;

    @Scheduled(fixedDelay = 30_000)
    public void cancelExpiredOrders() {

        LocalDateTime threshold =
                LocalDateTime.now().minusMinutes(15);

        List<Order> orders =
                orderRepository.findExpiredOrders(
                        Order.OrderStatus.RESERVED,
                        threshold
                );

        for (Order order : orders) {

            // Book 예약 취소
            try{
                orderService.cancelOrder(order.getId());
            } catch (Exception e) {
                log.error("성공한 주문으로서 주문만료 처리 실패입니다.", e);
            }

        }

    }

}
