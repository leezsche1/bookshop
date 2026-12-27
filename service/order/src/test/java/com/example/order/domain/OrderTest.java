package com.example.order.domain;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;


class OrderTest {
    @Test
    void reserve() {
        Order order = Order.create(1L, 100000L, 500L, 5L);
        order.reserve();

        Assertions.assertThat(order.getStatus()).isEqualTo(Order.OrderStatus.RESERVED);
    }

    @Test
    void confirm() {
        Order order = Order.create(1L, 100000L, 500L, 5L);
        order.confirm();
        Assertions.assertThat(order.getStatus()).isEqualTo(Order.OrderStatus.CONFIRMED);
    }

    @Test
    void cancel() {
        Order order = Order.create(1L, 100000L, 500L, 5L);
        order.reserve();
        order.cancel();
    }

}