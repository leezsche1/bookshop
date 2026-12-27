package com.example.order.controller.dto;

import com.example.order.service.dto.CreateOrderDTO;

import java.util.List;

public record CreateOrderRequestDTO(Long usePoint,
                                    Long priceAmount,
                                    List<OrderItem> orderItems,
                                    Long userId) {

    public CreateOrderDTO toCreateOrderDTO() {
        return new CreateOrderDTO(
                orderItems.stream().map(
                        orderItem -> new CreateOrderDTO.OrderItem(
                                orderItem.bookId, orderItem.quantity
                        )
                ).toList(), this.priceAmount, this.usePoint, userId
        );
    }


    public record OrderItem(Long bookId, Long quantity) {}


}
