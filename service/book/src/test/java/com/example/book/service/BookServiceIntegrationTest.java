package com.example.book.service;

import com.example.book.domain.Book;
import com.example.book.domain.BookReservation;
import com.example.book.repository.BookRepository;
import com.example.book.repository.BookReservationRepository;
import com.example.book.service.dto.BookReserveCancelDTO;
import com.example.book.service.dto.BookReserveConfirmDTO;
import com.example.book.service.dto.BookReserveDTO;
import com.example.book.service.dto.BookReserveResultDTO;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class BookServiceIntegrationTest {

    @Autowired
    private BookService bookService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private BookReservationRepository bookReservationRepository;

    private Long bookId;
    private static final String REQUEST_ID = "request-1";

    @BeforeEach
    void setUp() {
        Book book = Book.create(100L, 10000L);
        bookId = bookRepository.save(book).getId();
    }

    @AfterEach
    void tearDown() {
        bookReservationRepository.deleteAll();
        bookRepository.deleteAll();
    }

    @Test
    void 예약_결과가_DB_반영된다() {
        //given
        BookReserveDTO bookReserveDTO = createBookReserveDTO();

        //when
        BookReserveResultDTO result = bookService.tryReserve(bookReserveDTO);

        //then
        Book book = findBook();
        List<BookReservation> reservation = findReservation();

        assertThat(result.totalPrice()).isEqualTo(100000L);

        assertThat(book.getQuantity()).isEqualTo(100L);
        assertThat(book.getReservedQuantity()).isEqualTo(10L);

        assertThat(reservation.getFirst().getReservedQuantity()).isEqualTo(10L);
        assertThat(reservation.getFirst().getReservedPrice()).isEqualTo(100000L);

        assertThat(reservation.getFirst().getStatus()).isEqualTo(BookReservation.BookReservationStatus.RESERVED);
    }

    @Test
    void 중복_예약을_요청해도_재고는_한번_예약된다() {
        //given
        BookReserveDTO bookReserveDTO = createBookReserveDTO();

        //when
        BookReserveResultDTO firstResult = bookService.tryReserve(bookReserveDTO);
        BookReserveResultDTO secondResult = bookService.tryReserve(bookReserveDTO);
        //then
        assertThat(firstResult.totalPrice()).isEqualTo(secondResult.totalPrice());
        assertThat(findBook().getReservedQuantity()).isEqualTo(10L);

        assertThat(bookReservationRepository
                .findAllByRequestId(REQUEST_ID)).hasSize(1);
    }

    @Test
    void 예약_확정_DB에_반영된다() {
        //given
        bookService.tryReserve(createBookReserveDTO());

        //when
        bookService.confirmReserve(new BookReserveConfirmDTO(REQUEST_ID));

        //then
        Book book = findBook();
        List<BookReservation> reservation = findReservation();

        assertThat(book.getQuantity()).isEqualTo(90L);
        assertThat(book.getReservedQuantity()).isZero();

        assertThat(reservation.getFirst().getStatus())
                .isEqualTo(BookReservation.BookReservationStatus.CONFIRMED);
    }

    @Test
    void 중복_확정해도_재고는_한번만_차감된다() {
        //given
        bookService.tryReserve(createBookReserveDTO());

        //when
        bookService.confirmReserve(new BookReserveConfirmDTO(REQUEST_ID));
        bookService.confirmReserve(new BookReserveConfirmDTO(REQUEST_ID));

        //then
        assertThat(findBook().getQuantity()).isEqualTo(90L);
        assertThat(findBook().getReservedQuantity()).isZero();

        assertThat(findReservation().getFirst().getStatus())
                .isEqualTo(BookReservation.BookReservationStatus.CONFIRMED);
    }

    @Test
    void 예약_취소가_DB에_반영된다() {
        //given
        bookService.tryReserve(createBookReserveDTO());

        //when
        bookService.cancelReserve(new BookReserveCancelDTO(REQUEST_ID));

        //then
        assertThat(findBook().getQuantity()).isEqualTo(100L);
        assertThat(findBook().getReservedQuantity()).isEqualTo(0L);

        assertThat(findReservation().getFirst().getStatus()).isEqualTo(BookReservation.BookReservationStatus.CANCELLED);
    }

    @Test
    void 중복_취소해도_재고는_한번만_복구된다() {
        //given
        bookService.tryReserve(createBookReserveDTO());

        //when
        bookService.cancelReserve(new BookReserveCancelDTO(REQUEST_ID));
        bookService.cancelReserve(new BookReserveCancelDTO(REQUEST_ID));

        //then
        assertThat(findBook().getQuantity()).isEqualTo(100L);
        assertThat(findBook().getReservedQuantity()).isEqualTo(0L);

        assertThat(findReservation().getFirst().getStatus()).isEqualTo(BookReservation.BookReservationStatus.CANCELLED);
    }

    @Test
    void 여러_도서_중_하나라도_예약에_실패하면_전체_롤백된다() {
        //given
        BookReserveDTO bookReserveDTO = new BookReserveDTO(
                REQUEST_ID,
                List.of(
                        new BookReserveDTO.ReserveItem(1L, 10L),
                        new BookReserveDTO.ReserveItem(2L, 10L)
                )
        );

        //when & then
        assertThatThrownBy(() -> bookService.tryReserve(bookReserveDTO))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("해당하는 책이 없어요.");

        assertThat(findBook().getQuantity()).isEqualTo(100L);
        assertThat(findBook().getReservedQuantity()).isEqualTo(0L);

        assertThat(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .isEmpty();

    }


    private BookReserveDTO createBookReserveDTO() {
        return new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(bookId, 10L))
        );
    }

    private Book findBook() {
        return bookRepository.findById(bookId).orElseThrow();
    }

    private List<BookReservation> findReservation() {
        return bookReservationRepository
                .findAllByRequestId(REQUEST_ID);
    }


}