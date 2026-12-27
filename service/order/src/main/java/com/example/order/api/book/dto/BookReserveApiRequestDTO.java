package com.example.order.api.book.dto;

import java.util.List;

public record BookReserveApiRequestDTO(String requestId, List<ReserveItem> items) {

    public record ReserveItem(Long bookId, Long reservedQuantity) {}

}
