package com.example.order.service;

import com.example.order.api.book.BookApiClient;
import com.example.order.api.book.dto.BookReserveApiRequestDTO;
import com.example.order.api.book.dto.BookReserveCancelApiRequestDTO;
import com.example.order.cancelRequest.CancelRequestService;
import com.example.order.domain.Order;
import com.example.order.domain.OrderItem;
import com.example.order.repository.OrderItemRepository;
import com.example.order.repository.OrderRepository;
import com.example.order.service.dto.CreateOrderDTO;
import com.example.order.service.dto.CreateOrderResultDTO;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStateService orderStateService;
    private final CancelRequestService cancelRequestService;

    private final BookApiClient bookApiClient;

    private final Snowflake snowflake;

    @Transactional
    public CreateOrderResultDTO createOrder(CreateOrderDTO createOrderDTO) {
        Order order = orderRepository.save(
                Order.create(snowflake.nextId(), createOrderDTO.priceAmount(), createOrderDTO.usePoint(),
                        createOrderDTO.userId())
        );

        List<OrderItem> orderItems = createOrderDTO.orderItems().stream().map(
                orderItem -> OrderItem.create(order.getId(), orderItem.bookId(), orderItem.quantity())
        ).toList();

        orderItemRepository.saveAll(orderItems);

        return new CreateOrderResultDTO(order.getId(),
                createOrderDTO.priceAmount() - order.getUsePoint());
    }

    public boolean reserveOrder(Long orderId) {

        if (!orderRepository.existsById(orderId)) {
            throw new IllegalArgumentException("존재하지 않는 주문입니다.");
        }

        List<OrderItem> orderItems = orderItemRepository.findAllByOrderId(orderId);

        try{
            BookReserveApiRequestDTO bookReserveApiRequestDTO = new BookReserveApiRequestDTO(
                    String.valueOf(orderId),
                    orderItems.stream().map(
                            item -> new BookReserveApiRequestDTO.ReserveItem(
                                    item.getBookId(),
                                    item.getQuantity()
                            )
                    ).toList()
            );

            bookApiClient.reserve(bookReserveApiRequestDTO);

            orderStateService.reserve(orderId);

            return true;

        } catch (Exception e){
            cancelOrder(orderId);
            return false;
        }
    }

    public void confirmOrder(Long orderId) {

        if (!orderRepository.existsById(orderId)) {
            throw new IllegalArgumentException("존재하지 않는 주문입니다.");
        }
        orderStateService.confirm(orderId);
        //pending정책 제외. 아웃박스가 최종적으로 해결할 것이다.
    }

    public void cancelOrder(Long orderId) {

        if (!orderRepository.existsById(orderId)) {
            throw new IllegalArgumentException("존재하지 않는 주문입니다.");
        }

        orderStateService.cancel(orderId);

        sendAndDeleteRequest(orderId);
    }

    public void sendAndDeleteRequest(Long orderId) {
        BookReserveCancelApiRequestDTO bookReserveCancelApiRequestDTO =
                new BookReserveCancelApiRequestDTO(String.valueOf(orderId));
        bookApiClient.cancel(bookReserveCancelApiRequestDTO);
        //book서버로 취소요청!

        cancelRequestService.deleteCancelRequest(orderId);
        //cancel요청이 성공하면 cancelRequest삭제!
        //만약 위의 cancel요청이 실패하면 cancelRequest기록은 데이터 베이스에 있으니, 나중에 배치처리로 재시도가 가능하다.
    }

}
