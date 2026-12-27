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

        Order order = orderRepository.findById(orderId).orElseThrow(
                () -> new RuntimeException("해당하는 주문번호가 없어요.")
        );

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
        try{
            BookReserveConfirmApiRequestDTO bookReserveConfirmApiRequestDTO =
                    new BookReserveConfirmApiRequestDTO(String.valueOf(orderId));
            bookApiClient.confirm(bookReserveConfirmApiRequestDTO);

            orderStateService.confirm(orderId);
        } catch (Exception e){
            orderStateService.pending(orderId);
        }
    }

    public void cancelOrder(Long orderId) {
        BookReserveCancelApiRequestDTO bookReserveCancelApiRequestDTO =
                new BookReserveCancelApiRequestDTO(String.valueOf(orderId));

        bookApiClient.cancel(bookReserveCancelApiRequestDTO);

        orderStateService.cancel(orderId);
    }

}
