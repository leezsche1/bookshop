package com.example.order.service;

import com.example.order.domain.Order;
import com.example.order.repository.OrderItemRepository;
import com.example.order.repository.OrderRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OrderStateService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    @Transactional
    public void reserve(Long orderId) {
        Order order = findOrder(orderId);
        order.reserve();
    }

    @Transactional
    public void confirm(Long orderId) {
        Order order = findOrder(orderId);
        order.confirm();
    }

    @Transactional
    public void cancel(Long orderId) {
        Order order = findOrder(orderId);
        order.cancel();
    }

    @Transactional
    public void pending(Long orderId) {
        Order order = findOrder(orderId);
        order.pending();
    }

    private Order findOrder(Long orderId) {

        return orderRepository.findById(orderId).orElseThrow(
                () -> new RuntimeException("해당하는 주문번호가 없어요.")
        );
    }

}
