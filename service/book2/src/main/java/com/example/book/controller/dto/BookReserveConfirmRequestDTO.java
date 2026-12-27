package com.example.book.controller.dto;

import com.example.book.service.dto.BookReserveConfirmDTO;

public record BookReserveConfirmRequestDTO(String requestId) {

    public BookReserveConfirmDTO toBookReserveConfirmDTO() {
        return new BookReserveConfirmDTO(requestId);
    }

}
