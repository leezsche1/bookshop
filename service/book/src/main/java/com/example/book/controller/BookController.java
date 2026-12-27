package com.example.book.controller;

import com.example.book.controller.dto.BookReserveCancelRequestDTO;
import com.example.book.controller.dto.BookReserveConfirmRequestDTO;
import com.example.book.controller.dto.BookReserveRequestDTO;
import com.example.book.controller.dto.BookReserveResponseDTO;
import com.example.book.service.BookFacadeService;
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

    private final BookFacadeService bookFacadeService;
    private final RedisLockService redisLockService;

    @PostMapping("/book/reserve")
    public BookReserveResponseDTO reserve(@RequestBody BookReserveRequestDTO bookReserveRequestDTO) {
        System.out.println("[book reserve 요청] requestId=" + bookReserveRequestDTO.requestId());

        String key = "book:" + bookReserveRequestDTO.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, bookReserveRequestDTO.requestId());

        System.out.println("[book reserve 락 결과] requestId=" + bookReserveRequestDTO.requestId()
                + ", acquiredLock=" + acquiredLock);

        if (!acquiredLock) {
            throw new RuntimeException("락 획득에 실패했어요.");
        }

        try {
            BookReserveResultDTO bookReserveResultDTO =
                    bookFacadeService.tryReserve(bookReserveRequestDTO.toBookReserve());
            System.out.println("[book reserve 성공] requestId=" + bookReserveRequestDTO.requestId());

            return new BookReserveResponseDTO(bookReserveResultDTO.totalPrice());
        } catch (Exception e) {
            System.out.println("[book reserve 실패 requestId = " + bookReserveRequestDTO.requestId());
            throw e;
        } finally {
            redisLockService.releaseLock(key);
            System.out.println("[book reserve 락 해제] requestId=" + bookReserveRequestDTO.requestId());
        }
    }

    @PostMapping("/book/confirm")
    public void confirm(@RequestBody BookReserveConfirmRequestDTO bookReserveConfirmRequestDTO) {
        System.out.println("[book confirm 요청] requestId =" + bookReserveConfirmRequestDTO.requestId());

        String key = "book:" + bookReserveConfirmRequestDTO.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, bookReserveConfirmRequestDTO.requestId());


        System.out.println("[book confirm 락 결과] requestId=" + bookReserveConfirmRequestDTO.requestId()
                + ", acquiredLock=" + acquiredLock);

        if (!acquiredLock) {
            throw new RuntimeException("락 획득에 실패했어요.");
        }

        try {
            bookFacadeService.confirmReserve(bookReserveConfirmRequestDTO.toBookReserveConfirmDTO());
            System.out.println("[book confirm 성공] requestId=" + bookReserveConfirmRequestDTO.requestId());
        } catch (Exception e) {
            System.out.println("[book confirm 실패] requestId=" + bookReserveConfirmRequestDTO.requestId()
                    + ", message=" + e.getMessage());
            throw e;
        } finally {
            redisLockService.releaseLock(key);
            System.out.println("[book reserve 락 해제] requestId=" + bookReserveConfirmRequestDTO.requestId());
        }
    }

    @PostMapping("/book/cancel")
    public void cancel(@RequestBody BookReserveCancelRequestDTO bookReserveCancelRequestDTO) {
        System.out.println("[book cancel 요청] requestId=" + bookReserveCancelRequestDTO.requestId());

        String key = "book:" + bookReserveCancelRequestDTO.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, bookReserveCancelRequestDTO.requestId());

        System.out.println("[book cancel 락 결과] requestId=" + bookReserveCancelRequestDTO.requestId()
                + ", acquiredLock=" + acquiredLock);

        if(!acquiredLock) {
            throw new RuntimeException("cancel 락 획득에 실패했어요. requestId="
                    + bookReserveCancelRequestDTO.requestId());
        }

        try{
            bookFacadeService.cancelReserve(bookReserveCancelRequestDTO.toBookReserveCancelDTO());
            System.out.println("[book cancel 성공] requestId=" + bookReserveCancelRequestDTO.requestId());
        } catch (Exception e) {
            System.out.println("[book cancel 실패] requestId=" + bookReserveCancelRequestDTO.requestId()
                    + ", message=" + e.getMessage());
            throw e;
        } finally {
            redisLockService.releaseLock(key);
            System.out.println("[book cancel 락 해제] requestId=" + bookReserveCancelRequestDTO.requestId());
        }
    }
}
