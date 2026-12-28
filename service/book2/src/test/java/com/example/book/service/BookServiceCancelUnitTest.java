package com.example.book.service;

import com.example.book.cancelRequest.CancelRequestBeforeReservationRepository;
import com.example.book.domain.BookReservation;
import com.example.book.repository.BookRedisRepository;
import com.example.book.repository.BookRepository;
import com.example.book.repository.BookReservationRepository;
import com.example.book.service.dto.BookReserveCancelDTO;
import com.example.book.service.dto.BookReserveDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BookServiceCancelUnitTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private BookReservationRepository bookReservationRepository;

    @Mock
    private BookRedisRepository bookRedisRepository;

    @Mock
    private CancelRequestBeforeReservationRepository
            cancelRequestBeforeReservationRepository;

    @InjectMocks
    private BookService bookService;

    private static final String REQUEST_ID = "1";

    private static final Long BOOK_ID = 1L;


    @Test
    void 예약보다_취소가_먼저_도착하면_취소요청을_저장한다() {

        // given
        BookReserveCancelDTO request =
                new BookReserveCancelDTO(REQUEST_ID);

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of());

        given(cancelRequestBeforeReservationRepository.existsByOrderId(1L))
                .willReturn(false);

        // when
        bookService.cancelReserve(request);

        // then
        verify(cancelRequestBeforeReservationRepository)
                .save(any());

        verify(bookRedisRepository, never())
                .cancel(anyLong(), anyLong());
    }


    @Test
    void 이미_취소요청이_존재하면_중복_저장하지_않는다() {

        // given
        BookReserveCancelDTO request =
                new BookReserveCancelDTO(REQUEST_ID);

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of());

        given(cancelRequestBeforeReservationRepository.existsByOrderId(1L))
                .willReturn(true);

        // when
        bookService.cancelReserve(request);

        // then
        verify(cancelRequestBeforeReservationRepository, never())
                .save(any());

        verify(bookRedisRepository, never())
                .cancel(anyLong(), anyLong());
    }


    @Test
    void 취소보다_늦게_도착한_예약요청은_거부한다() {

        // given
        BookReserveDTO request = new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(BOOK_ID, 5L))
        );

        given(cancelRequestBeforeReservationRepository.existsByOrderId(1L))
                .willReturn(true);

        // when & then
        assertThatThrownBy(
                () -> bookService.tryReserve(request)
        ).isInstanceOf(IllegalStateException.class);

        verify(bookRedisRepository, never())
                .reserve(anyLong(), anyLong());

        verify(bookRedisRepository, never())
                .initAndReserve(anyLong(), anyLong(), anyLong());

        verify(bookReservationRepository, never())
                .save(any());
    }


    @Test
    void 이미_취소된_예약은_재고를_다시_복원하지_않는다() {

        // given
        BookReservation reservation = BookReservation.create(
                REQUEST_ID,
                BOOK_ID,
                5L,
                50_000L
        );

        reservation.cancel();

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of(reservation));

        BookReserveCancelDTO request =
                new BookReserveCancelDTO(REQUEST_ID);

        // when
        bookService.cancelReserve(request);

        // then
        verify(bookRedisRepository, never())
                .cancel(anyLong(), anyLong());

        verify(bookReservationRepository, never())
                .save(any());
    }


    @Test
    void 여러_도서를_예약한_주문을_중복_취소해도_각각의_재고는_한번만_복원된다() {

        // given
        BookReservation first = BookReservation.create(
                REQUEST_ID,
                1L,
                5L,
                50_000L
        );

        BookReservation second = BookReservation.create(
                REQUEST_ID,
                2L,
                3L,
                30_000L
        );

        given(bookReservationRepository.findAllByRequestId(REQUEST_ID))
                .willReturn(List.of(first, second));

        BookReserveCancelDTO request =
                new BookReserveCancelDTO(REQUEST_ID);

        // when
        bookService.cancelReserve(request);
        bookService.cancelReserve(request);

        // then
        verify(bookRedisRepository, times(1))
                .cancel(1L, 5L);

        verify(bookRedisRepository, times(1))
                .cancel(2L, 3L);

        assertThat(first.getStatus())
                .isEqualTo(BookReservation.BookReservationStatus.CANCELLED);

        assertThat(second.getStatus())
                .isEqualTo(BookReservation.BookReservationStatus.CANCELLED);
    }

}
