package com.example.book.controller.dto;

import com.example.book.service.dto.BookReserveCancelDTO;

public record BookReserveCancelRequestDTO(String requestId) {

    public BookReserveCancelDTO toBookReserveCancelDTO() {
        return new BookReserveCancelDTO(this.requestId);
    }

}
