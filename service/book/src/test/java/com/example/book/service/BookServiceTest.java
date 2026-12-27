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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.BDDMockito;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private BookReservationRepository bookReservationRepository;

    @InjectMocks
    private BookService bookService;

    private static final String REQUEST_ID = "request-1";
    private static final Long BOOK_ID = 1L;

    @Test
    void 도서를_정상적으로_예약한다() {
        //given
        Book book = Book.create(100L, 10000L);
        ReflectionTestUtils.setField(book, "id", BOOK_ID);

        BookReserveDTO bookReserveDTO = new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(BOOK_ID, 10L))
        );

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of());
        given(bookRepository.findById(BOOK_ID))
                .willReturn(Optional.of(book));

        //when
        BookReserveResultDTO bookReserveResultDTO = bookService.tryReserve(bookReserveDTO);

        //then
        assertThat(bookReserveResultDTO.totalPrice()).isEqualTo(100000L);
        assertThat(book.getQuantity()).isEqualTo(100L);
        assertThat(book.getReservedQuantity()).isEqualTo(10L);

        ArgumentCaptor<BookReservation> captor =
                ArgumentCaptor.forClass(BookReservation.class);

        verify(bookReservationRepository).save(captor.capture());

        BookReservation reservation = captor.getValue();

        assertThat(reservation.getRequestId()).isEqualTo(REQUEST_ID);
        assertThat(reservation.getBookId()).isEqualTo(BOOK_ID);
        assertThat(reservation.getReservedQuantity()).isEqualTo(10L);
        assertThat(reservation.getReservedPrice()).isEqualTo(100000L);

    }

    @Test
    void 이미_예약된_요청이면_기존_결과를_반환한다() {

        //given
        BookReservation reservation = createBookReservation();
        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of(reservation));
        BookReserveDTO bookReserveDTO = new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(BOOK_ID, 10L))
        );

        //when
        BookReserveResultDTO result = bookService.tryReserve(bookReserveDTO);

        //then
        assertThat(result.totalPrice()).isEqualTo(100000L);
        verify(bookRepository, never()).save(any());
        verify(bookReservationRepository, never()).save(any());

    }

    @Test
    void 존재하지_않는_도서를_예약하면_실패한다() {
        //given
        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of());
        given(bookRepository.findById(BOOK_ID)).willReturn(Optional.empty());

        BookReserveDTO bookReserveDTO = new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(BOOK_ID, 10L))
        );

        //when
        assertThatThrownBy(() -> bookService.tryReserve(bookReserveDTO))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("해당하는 책이 없어요.");

        //then
        verify(bookReservationRepository, never()).save(any());

    }

    @Test
    void 예약을_정상적으로_확정한다() {
        //given
        Book book = Book.create(100L, 10000L);
        book.reserve(10L);

        BookReservation bookReservation = createBookReservation();

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of(bookReservation));

        given(bookRepository.findById(BOOK_ID)).willReturn(Optional.of(book));

        BookReserveConfirmDTO bookReserveConfirmDTO = new BookReserveConfirmDTO(REQUEST_ID);

        //when
        bookService.confirmReserve(bookReserveConfirmDTO);

        //then
        assertThat(book.getQuantity()).isEqualTo(90L);
        assertThat(bookReservation.getStatus()).isEqualTo(BookReservation.BookReservationStatus.CONFIRMED);
    }

    @Test
    void 이미_확정한_예약이면_기존_결과를_반환한다() {
        //given
        BookReservation firstBookReservation = createBookReservation();
        firstBookReservation.confirm();

        BookReservation secondBookReservation = createBookReservation();
        secondBookReservation.confirm();

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of(firstBookReservation, secondBookReservation));
        BookReserveConfirmDTO bookReserveConfirmDTO = new BookReserveConfirmDTO(REQUEST_ID);

        //when
        bookService.confirmReserve(bookReserveConfirmDTO);

        //then
        verify(bookReservationRepository, never()).save(any());
        verify(bookRepository, never()).save(any());

    }

    @Test
    void 예약을_정상적으로_취소한다() {
        //given
        Book book = Book.create(100L, 10000L);
        book.reserve(20L);

        BookReservation firstBookReservation = createBookReservation();
        BookReservation secondBookReservation = createBookReservation();

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of(firstBookReservation, secondBookReservation));
        given(bookRepository.findById(BOOK_ID)).willReturn(Optional.of(book));

        BookReserveCancelDTO bookReserveCancelDTO = new BookReserveCancelDTO(REQUEST_ID);

        //when
        bookService.cancelReserve(bookReserveCancelDTO);

        //then
        assertThat(book.getQuantity()).isEqualTo(100L);
        assertThat(book.getReservedQuantity()).isEqualTo(0L);
        assertThat(firstBookReservation.getStatus()).isEqualTo(BookReservation.BookReservationStatus.CANCELLED);
        assertThat(secondBookReservation.getStatus()).isEqualTo(BookReservation.BookReservationStatus.CANCELLED);

    }





    private BookReservation createBookReservation() {
        return BookReservation.of(
                REQUEST_ID,
                BOOK_ID,
                10L,
                100000L
        );
    }

}