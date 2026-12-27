package com.example.order.service.dto;

import java.util.List;

public record CreateOrderDTO(List<OrderItem> orderItems,
                             Long priceAmount,
                             Long usePoint,
                             Long userId
                             ) {

    public record OrderItem(Long bookId, Long quantity) {}


}
