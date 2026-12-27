package com.example.order.service;

import com.example.order.api.book.BookApiClient;
import com.example.order.api.book.dto.BookReserveApiRequestDTO;
import com.example.order.api.book.dto.BookReserveCancelApiRequestDTO;
import com.example.order.api.book.dto.BookReserveConfirmApiRequestDTO;
import com.example.order.domain.Order;
import com.example.order.domain.OrderItem;
import com.example.order.repository.OrderItemRepository;
import com.example.order.repository.OrderRepository;
import com.example.order.service.dto.CreateOrderDTO;
import com.example.order.service.dto.CreateOrderResultDTO;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

@SpringBootTest
class OrderServiceIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @MockitoBean
    private BookApiClient bookApiClient;

    private CreateOrderDTO request;
    private Long createdOrderId;

    @BeforeEach
    void setUp() {
        request = new CreateOrderDTO(
                List.of(new CreateOrderDTO.OrderItem(1L, 5L)),
                50_000L,
                5_000L,
                1L
        );
    }

    @AfterEach
    void tearDown() {
        if (createdOrderId == null) {
            return;
        }

        orderItemRepository.deleteAll(
                orderItemRepository.findAllByOrderId(createdOrderId)
        );
        orderRepository.deleteById(createdOrderId);
    }

    @Test
    void 주문을_생성하면_주문과_주문항목이_DB에_저장된다() {
        // when
        CreateOrderResultDTO result = orderService.createOrder(request);
        createdOrderId = result.orderId();

        // then
        assertThat(result.totalPrice()).isEqualTo(45_000L);

        Order savedOrder = orderRepository.findById(createdOrderId).orElseThrow();
        assertThat(savedOrder.getUsePoint()).isEqualTo(5_000L);

        List<OrderItem> savedItems = orderItemRepository.findAllByOrderId(createdOrderId);
        assertThat(savedItems).hasSize(1);

        OrderItem savedItem = savedItems.get(0);
        assertThat(savedItem.getOrderId()).isEqualTo(createdOrderId);
        assertThat(savedItem.getBookId()).isEqualTo(1L);
        assertThat(savedItem.getQuantity()).isEqualTo(5L);
    }

    @Test
    void 주문을_예약한다() {
        // given
        CreateOrderResultDTO result = orderService.createOrder(request);
        createdOrderId = result.orderId();

        // when
        boolean reserved = orderService.reserveOrder(createdOrderId);

        // then
        assertThat(reserved).isTrue();
        verify(bookApiClient).reserve(any(BookReserveApiRequestDTO.class));

        Order savedOrder = orderRepository.findById(createdOrderId).orElseThrow();
        assertThat(savedOrder.getStatus()).isEqualTo(Order.OrderStatus.RESERVED);

    }

    @Test
    void 주문을_확정한다() {
        // given
        CreateOrderResultDTO result = orderService.createOrder(request);
        createdOrderId = result.orderId();
        assertThat(orderService.reserveOrder(createdOrderId)).isTrue();

        // when
        orderService.confirmOrder(createdOrderId);

        // then
        verify(bookApiClient).confirm(any(BookReserveConfirmApiRequestDTO.class));

        Order savedOrder = orderRepository.findById(createdOrderId).orElseThrow();
        assertThat(savedOrder.getStatus()).isEqualTo(Order.OrderStatus.CONFIRMED);
    }

    @Test
    void 주문을_취소한다() {
        // given
        CreateOrderResultDTO result = orderService.createOrder(request);
        createdOrderId = result.orderId();
        assertThat(orderService.reserveOrder(createdOrderId)).isTrue();

        // when
        orderService.cancelOrder(createdOrderId);

        // then
        verify(bookApiClient).cancel(any(BookReserveCancelApiRequestDTO.class));

        Order savedOrder = orderRepository.findById(createdOrderId).orElseThrow();
        assertThat(savedOrder.getStatus()).isEqualTo(Order.OrderStatus.CANCELLED);
    }

    @Test
    void 주문확정_실패_시_Pending처리한다() {
        // given
        CreateOrderResultDTO result = orderService.createOrder(request);
        createdOrderId = result.orderId();
        assertThat(orderService.reserveOrder(createdOrderId)).isTrue();

        willThrow(new RuntimeException("도서 확정 실패"))
                .given(bookApiClient)
                .confirm(any(BookReserveConfirmApiRequestDTO.class));

        // when
        orderService.confirmOrder(createdOrderId);

        // then
        Order savedOrder = orderRepository.findById(createdOrderId).orElseThrow();
        assertThat(savedOrder.getStatus()).isEqualTo(Order.OrderStatus.PENDING);
    }

}