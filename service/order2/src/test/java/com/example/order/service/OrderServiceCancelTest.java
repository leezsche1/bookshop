package com.example.order.service;

import com.example.order.api.book.BookApiClient;
import com.example.order.cancelRequest.CancelRequest;
import com.example.order.cancelRequest.CancelRequestRepository;
import com.example.order.cancelRequest.CancelRequestScheduler;
import com.example.order.domain.Order;
import com.example.order.repository.OrderItemRepository;
import com.example.order.repository.OrderRepository;
import com.example.order.service.dto.CreateOrderDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/order_test",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "toss.secret-key=test"
})
public class OrderServiceCancelTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private CancelRequestRepository cancelRequestRepository;

    @MockitoBean
    private BookApiClient bookApiClient;

    @MockitoBean
    private CancelRequestScheduler scheduledBean;

    private CancelRequestScheduler cancelRequestScheduler;

    private Long orderId;


    @BeforeEach
    void setUp() {

        CreateOrderDTO request = new CreateOrderDTO(
                List.of(new CreateOrderDTO.OrderItem(1L, 5L)),
                50_000L,
                5_000L,
                1L
        );

        orderId = orderService.createOrder(request).orderId();

        cancelRequestScheduler = new CancelRequestScheduler(
                cancelRequestRepository,
                orderService
        );
    }


    @AfterEach
    void tearDown() {

        cancelRequestRepository.deleteAll();

        orderItemRepository.deleteAll(
                orderItemRepository.findAllByOrderId(orderId)
        );

        orderRepository.deleteById(orderId);
    }


    @Test
    void 예약에_실패하고_취소에_성공하면_주문은_취소되고_취소요청은_삭제된다() {

        // given
        given(bookApiClient.reserve(any()))
                .willThrow(new RuntimeException("예약 API 실패"));

        // when
        boolean result = orderService.reserveOrder(orderId);

        // then
        Order order = orderRepository.findById(orderId).orElseThrow();

        assertThat(result).isFalse();

        assertThat(order.getStatus())
                .isEqualTo(Order.OrderStatus.CANCELLED);

        assertThat(cancelRequestRepository.findAll())
                .isEmpty();

        verify(bookApiClient).cancel(any());
    }


    @Test
    void 예약과_취소가_모두_실패하면_주문은_취소되고_취소요청은_저장된다() {

        // given
        given(bookApiClient.reserve(any()))
                .willThrow(new RuntimeException("예약 API 실패"));

        willThrow(new RuntimeException("취소 API 실패"))
                .given(bookApiClient).cancel(any());

        // when & then
        assertThatThrownBy(
                () -> orderService.reserveOrder(orderId)
        ).isInstanceOf(RuntimeException.class);

        Order order = orderRepository.findById(orderId).orElseThrow();

        List<CancelRequest> cancelRequests =
                cancelRequestRepository.findAll();

        assertThat(order.getStatus())
                .isEqualTo(Order.OrderStatus.CANCELLED);

        assertThat(cancelRequests).hasSize(1);

        assertThat(cancelRequests.get(0).getOrderId())
                .isEqualTo(orderId);
    }


    @Test
    void 취소_API가_실패하면_취소요청이_DB에_남는다() {

        // given
        willThrow(new RuntimeException("취소 API 실패"))
                .given(bookApiClient).cancel(any());

        // when & then
        assertThatThrownBy(
                () -> orderService.cancelOrder(orderId)
        ).isInstanceOf(RuntimeException.class);

        Order order = orderRepository.findById(orderId).orElseThrow();

        List<CancelRequest> cancelRequests =
                cancelRequestRepository.findAll();

        assertThat(order.getStatus())
                .isEqualTo(Order.OrderStatus.CANCELLED);

        assertThat(cancelRequests).hasSize(1);

        assertThat(cancelRequests.get(0).getOrderId())
                .isEqualTo(orderId);
    }


    @Test
    void 배치_재시도에_성공하면_취소요청이_삭제된다() {

        // given
        CancelRequest cancelRequest = CancelRequest.create(orderId);

        ReflectionTestUtils.setField(
                cancelRequest,
                "createdAt",
                LocalDateTime.now().minusSeconds(20)
        );

        cancelRequestRepository.save(cancelRequest);

        // when
        cancelRequestScheduler.retryCancelRequests();

        // then
        assertThat(cancelRequestRepository.findAll())
                .isEmpty();

        verify(bookApiClient).cancel(any());
    }


    @Test
    void 배치_재시도에_실패하면_취소요청이_DB에_남는다() {

        // given
        CancelRequest cancelRequest = CancelRequest.create(orderId);

        ReflectionTestUtils.setField(
                cancelRequest,
                "createdAt",
                LocalDateTime.now().minusSeconds(20)
        );

        cancelRequestRepository.save(cancelRequest);

        willThrow(new RuntimeException("취소 API 실패"))
                .given(bookApiClient).cancel(any());

        // when
        cancelRequestScheduler.retryCancelRequests();

        // then
        List<CancelRequest> cancelRequests =
                cancelRequestRepository.findAll();

        assertThat(cancelRequests).hasSize(1);

        assertThat(cancelRequests.get(0).getOrderId())
                .isEqualTo(orderId);

        verify(bookApiClient).cancel(any());
    }


    @Test
    void 생성된지_10초가_지나지_않은_취소요청은_재시도하지_않는다() {

        // given
        CancelRequest cancelRequest = CancelRequest.create(orderId);

        cancelRequestRepository.save(cancelRequest);

        // when
        cancelRequestScheduler.retryCancelRequests();

        // then
        assertThat(cancelRequestRepository.findAll())
                .hasSize(1);

        verify(bookApiClient, never()).cancel(any());
    }
}
