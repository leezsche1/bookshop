package com.example.order.service;

import com.example.order.api.book.BookApiClient;
import com.example.order.cancelRequest.CancelRequestService;
import com.example.order.repository.OrderItemRepository;
import com.example.order.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.BDDMockito;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrderServiceUnitTest {


    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderStateService orderStateService;

    @Mock
    private CancelRequestService cancelRequestService;

    @Mock
    private BookApiClient bookApiClient;

    @Mock
    private Snowflake snowflake;

    @InjectMocks
    private OrderService orderService;


    @Test
    void 예약_API가_실패하면_주문을_취소한다() {

        // given
        Long orderId = 1L;

        given(orderRepository.existsById(orderId))
                .willReturn(true);

        given(orderItemRepository.findAllByOrderId(orderId))
                .willReturn(List.of());

        given(bookApiClient.reserve(any()))
                .willThrow(new RuntimeException("예약 API 실패"));

        // when
        boolean result = orderService.reserveOrder(orderId);

        // then
        assertThat(result).isFalse();

        verify(orderStateService, never()).reserve(orderId);
        verify(orderStateService).cancel(orderId);
        verify(bookApiClient).cancel(any());
        verify(cancelRequestService).deleteCancelRequest(orderId);
    }


    @Test
    void 취소_API가_실패하면_취소요청을_삭제하지_않는다() {

        // given
        Long orderId = 1L;

        willThrow(new RuntimeException("취소 API 실패"))
                .given(bookApiClient).cancel(any());

        // when & then
        assertThatThrownBy(
                () -> orderService.sendAndDeleteRequest(orderId)
        ).isInstanceOf(RuntimeException.class);

        verify(bookApiClient).cancel(any());

        verify(cancelRequestService, never())
                .deleteCancelRequest(orderId);
    }


    @Test
    void 취소_API가_성공하면_취소요청을_삭제한다() {

        // given
        Long orderId = 1L;

        // when
        orderService.sendAndDeleteRequest(orderId);

        // then
        verify(bookApiClient).cancel(any());

        verify(cancelRequestService)
                .deleteCancelRequest(orderId);
    }


    @Test
    void 취소_API가_성공하더라도_취소요청_삭제에_실패하면_예외가_발생한다() {

        // given
        Long orderId = 1L;

        willThrow(new RuntimeException("DB 삭제 실패"))
                .given(cancelRequestService)
                .deleteCancelRequest(orderId);

        // when & then
        assertThatThrownBy(
                () -> orderService.sendAndDeleteRequest(orderId)
        ).isInstanceOf(RuntimeException.class);

        verify(bookApiClient).cancel(any());

        verify(cancelRequestService)
                .deleteCancelRequest(orderId);
    }


    @Test
    void 취소요청을_재시도하면_주문상태를_다시_변경하지_않는다() {

        // given
        Long orderId = 1L;

        // when
        orderService.sendAndDeleteRequest(orderId);

        // then
        verify(orderStateService, never()).cancel(orderId);

        verify(bookApiClient).cancel(any());

        verify(cancelRequestService)
                .deleteCancelRequest(orderId);
    }


}