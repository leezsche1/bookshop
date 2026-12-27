package com.example.order.service;

import com.example.order.cancelRequest.CancelRequest;
import com.example.order.cancelRequest.CancelRequestRepository;
import com.example.order.domain.Order;
import com.example.order.domain.OrderItem;
import com.example.order.outbox.OrderConfirmedEventPayload;
import com.example.order.outbox.OutboxEventPublisher;
import com.example.order.repository.OrderItemRepository;
import com.example.order.repository.OrderRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderStateService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    private final OutboxEventPublisher outboxEventPublisher;

    private final CancelRequestRepository cancelRequestRepository;

    @Transactional
    public void reserve(Long orderId) {
        Order order = findOrder(orderId);
        order.reserve();
    }

    @Transactional
    public void confirm(Long orderId) {
        Order order = findOrder(orderId);
        order.confirm();

        List<OrderItem> orderItems = orderItemRepository.findAllByOrderId(orderId);

        List<OrderConfirmedEventPayload.ReservedItem> reservedItems = orderItems.stream().map(
                orderItem -> new OrderConfirmedEventPayload.ReservedItem(
                        orderItem.getBookId(), orderItem.getQuantity()
                )
        ).toList();

        outboxEventPublisher.publish(OrderConfirmedEventPayload.builder()
                .orderId(orderId)
                .memberId(1L)
                .totalPrice(order.getTotalPrice())
                .reservedItemList(reservedItems)
                .build());
        //이벤트 생성
    }

    @Transactional
    public void cancel(Long orderId) {
        Order order = findOrder(orderId);
        order.cancel();

        cancelRequestRepository.save(
                CancelRequest.create(orderId)
        );
    }

    private Order findOrder(Long orderId) {

        return orderRepository.findByIdForUpdate(orderId).orElseThrow(
                () -> new RuntimeException("해당하는 주문번호가 없어요.")
        );
    }


}
