package com.example.book.controller.dto;

import com.example.book.service.dto.BookReserveDTO;

import java.util.List;

public record BookReserveRequestDTO(String requestId, List<ReserveItem> items) {

    public BookReserveDTO toBookReserve() {
        return new BookReserveDTO(
                requestId,
                items.stream()
                        .map(item -> new BookReserveDTO.ReserveItem(
                                item.bookId,
                                item.reserveQuantity
                        )).toList()
        );
    }

    public record ReserveItem(
            Long bookId,
            Long reserveQuantity
    ) {}
}
