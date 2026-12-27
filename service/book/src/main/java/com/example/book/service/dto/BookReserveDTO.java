package com.example.book.service.dto;

import java.util.List;

public record BookReserveDTO(String requestId, List<ReserveItem> items) {

    public record ReserveItem(Long bookId, Long reservedQuantity) {}

}
