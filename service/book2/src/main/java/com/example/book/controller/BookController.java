package com.example.book.controller;

import com.example.book.controller.dto.BookReserveCancelRequestDTO;
import com.example.book.controller.dto.BookReserveConfirmRequestDTO;
import com.example.book.controller.dto.BookReserveRequestDTO;
import com.example.book.controller.dto.BookReserveResponseDTO;
import com.example.book.service.BookService;
import com.example.book.service.RedisLockService;
import com.example.book.service.dto.BookReserveResultDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class BookController {
    private final BookService bookService;
    private final RedisLockService redisLockService;

    @PostMapping("/book/reserve")
    public BookReserveResponseDTO reserve(@RequestBody BookReserveRequestDTO bookReserveRequestDTO) {
        String key = "book:" + bookReserveRequestDTO.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, bookReserveRequestDTO.requestId());

        if (!acquiredLock) {
            throw new RuntimeException("락 획득에 실패했어요.");
        }

        try {
            BookReserveResultDTO bookReserveResultDTO = bookService.tryReserve(bookReserveRequestDTO.toBookReserveDTO());
            return new BookReserveResponseDTO(bookReserveResultDTO.totalPrice());
        } finally {
            redisLockService.releaseLock(key);
        }
    }

    @PostMapping("/book/confirm")
    public void confirm(@RequestBody BookReserveConfirmRequestDTO bookReserveConfirmRequestDTO) {
        String key = "book:" + bookReserveConfirmRequestDTO.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, bookReserveConfirmRequestDTO.requestId());

        if (!acquiredLock) {
            throw new RuntimeException("락 획득에 실패했어요.");
        }

        try {
//            bookService.confirmReservePessimistic(bookReserveConfirmRequestDTO.toBookReserveConfirmDTO());
            bookService.confirmReserveAtomicUpdate(bookReserveConfirmRequestDTO.toBookReserveConfirmDTO());
        } finally {
            redisLockService.releaseLock(key);
        }
    }

    @PostMapping("/book/cancel")
    public void cancel(@RequestBody BookReserveCancelRequestDTO bookReserveCancelRequestDTO) {
        String key = "book:" + bookReserveCancelRequestDTO.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, bookReserveCancelRequestDTO.requestId());

        if (!acquiredLock) {
            throw new RuntimeException("락 획득에 실패했어요.");
        }

        try {
            bookService.cancelReserve(bookReserveCancelRequestDTO.toBookReserveCancelDTO());
        } finally {
            redisLockService.releaseLock(key);
        }
    }

}
