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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.BDDMockito;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderStateService orderStateService;

    @Mock
    private BookApiClient bookApiClient;

    @Mock
    private Snowflake snowflake;

    @InjectMocks
    private OrderService orderService;

    @Test
    void 주문을_생성한다() {

        //given
        CreateOrderDTO createOrderDTO = new CreateOrderDTO(
                List.of(new CreateOrderDTO.OrderItem(1L, 5L)),
                50000L,
                5000L,
                1L
        );

        Order order = Order.create(1L, 50000L, 5000L, 1L);

        BDDMockito.given(snowflake.nextId()).willReturn(1L);
        BDDMockito.given(orderRepository.save(any(Order.class))).willReturn(order);

        //when
        CreateOrderResultDTO result = orderService.createOrder(createOrderDTO);

        //then
        assertThat(result.totalPrice()).isEqualTo(45000L);

        ArgumentCaptor<Order> orderArgumentCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderArgumentCaptor.capture());

        assertThat(orderArgumentCaptor.getValue().getId()).isEqualTo(1L);
        assertThat(orderArgumentCaptor.getValue().getTotalPrice()).isEqualTo(45000L);

        ArgumentCaptor<Iterable<OrderItem>> orderItemArgumentCaptor = ArgumentCaptor.captor();
        verify(orderItemRepository).saveAll(orderItemArgumentCaptor.capture());

        Iterable<OrderItem> actualOrderItem = orderItemArgumentCaptor.getValue();
        assertThat(actualOrderItem).hasSize(1);

        OrderItem actualItem = actualOrderItem.iterator().next();
        assertThat(actualItem.getOrderId()).isEqualTo(1L);
        assertThat(actualItem.getBookId()).isEqualTo(1L);
        assertThat(actualItem.getQuantity()).isEqualTo(5L);


    }

    @Test
    void 예약에_성공한다() {
        //given
        Long orderId = 1L;
        Order order = Order.create(1L, 50000L, 5000L, 1L);
        OrderItem orderItem = OrderItem.create(orderId, 1L, 5L);

        BDDMockito.given(orderRepository.findById(orderId)).willReturn(Optional.of(order));
        BDDMockito.given(orderItemRepository.findAllByOrderId(orderId)).willReturn(List.of(orderItem));

        //when
        boolean reserved = orderService.reserveOrder(1L);

        //then
        assertThat(reserved).isTrue();
        verify(bookApiClient).reserve(any(BookReserveApiRequestDTO.class));
        verify(orderStateService).reserve(orderId);
    }

    @Test
    void 예약_시_주문이_없으면_예외를_던진다() {
        //given
        Long orderId = 1L;
        BDDMockito.given(orderRepository.findById(orderId)).willReturn(Optional.empty());

        //when & then
        Assertions.assertThatThrownBy(() -> orderService.reserveOrder(orderId))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("해당하는 주문번호가 없어요.");

        BDDMockito.verify(bookApiClient, never()).reserve(any(BookReserveApiRequestDTO.class));
        BDDMockito.verify(orderStateService, never()).reserve(orderId);

    }

    @Test
    void 예약_시_주문에_실패하면_false를_반환한다() {
        //given
        Long orderId = 1L;
        Order order = Order.create(1L, 50000L, 5000L, 1L);
        OrderItem orderItem = OrderItem.create(1L, 1L, 5L);
        BDDMockito.given(orderRepository.findById(orderId)).willReturn(Optional.of(order));
        BDDMockito.given(orderItemRepository.findAllByOrderId(orderId)).willReturn(List.of(orderItem));

        BDDMockito.given(bookApiClient.reserve(any(BookReserveApiRequestDTO.class)))
                .willThrow(new RuntimeException("재고 부족"));
        //when
        boolean reserved = orderService.reserveOrder(orderId);

        //then
        Assertions.assertThat(reserved).isFalse();

    }

    @Test
    void 주문을_확정한다() {
        //given
        Long orderId = 1L;

        //when
        orderService.confirmOrder(orderId);

        //then
        verify(bookApiClient).confirm(any(BookReserveConfirmApiRequestDTO.class));
        verify(orderStateService).confirm(1L);
    }

    @Test
    void 주문확정에_실패하면_pending처리한다() {
        //given
        Long orderId = 1L;

        willThrow(new RuntimeException("오류 발생"))
                .given(bookApiClient).confirm(any(BookReserveConfirmApiRequestDTO.class));

        //when
        orderService.confirmOrder(orderId);

        //then
        verify(orderStateService).pending(orderId);
        verify(orderStateService, never()).confirm(orderId);
    }

    @Test
    void 주문을_취소한다() {
        //given
        Long orderId = 1L;

        // when
        orderService.cancelOrder(orderId);

        // then
        verify(bookApiClient).cancel(any(BookReserveCancelApiRequestDTO.class));
        verify(orderStateService).cancel(orderId);
    }

    @Test
    void 주문취소에_실패해도_어떤조치를_취하지_않는다() {
        // given
        Long orderId = 1L;
        willThrow(new RuntimeException("도서 취소 실패"))
                .given(bookApiClient).cancel(any(BookReserveCancelApiRequestDTO.class));

        // when & then
        assertThatThrownBy(() -> orderService.cancelOrder(orderId))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("도서 취소 실패");

        verify(orderStateService, never()).cancel(orderId);
    }

}