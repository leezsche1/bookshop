package com.example.book.service;


import com.example.book.cancelRequest.CancelRequestBeforeReservationRepository;
import com.example.book.domain.Book;
import com.example.book.domain.BookReservation;
import com.example.book.repository.BookRepository;
import com.example.book.repository.BookReservationRepository;
import com.example.book.service.dto.BookReserveCancelDTO;
import com.example.book.service.dto.BookReserveDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/book_test",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.data.redis.database=15",
        "spring.kafka.listener.auto-startup=false"
})
public class BookServiceCancelIntegrationTest {

    @Autowired
    private BookService bookService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private BookReservationRepository bookReservationRepository;

    @Autowired
    private CancelRequestBeforeReservationRepository
            cancelRequestBeforeReservationRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @MockitoBean
    private KafkaListenerEndpointRegistry kafkaListenerEndpointRegistry;

    private Long bookId;

    private String stockKey;

    private static final String REQUEST_ID = "1";


    @BeforeEach
    void setUp() {

        Book book = Book.create(100L, 10_000L);

        bookId = bookRepository.save(book).getId();

        stockKey = "book:%d:available".formatted(bookId);

        redisTemplate.opsForValue().set(stockKey, "100");
    }


    @AfterEach
    void tearDown() {

        bookReservationRepository.deleteAll();

        cancelRequestBeforeReservationRepository.deleteAll();

        bookRepository.deleteById(bookId);

        redisTemplate.delete(stockKey);
    }


    @Test
    void 예약보다_취소가_먼저_도착하면_취소기록만_저장한다() {

        // given
        BookReserveCancelDTO request =
                new BookReserveCancelDTO(REQUEST_ID);

        // when
        bookService.cancelReserve(request);

        // then
        assertThat(
                cancelRequestBeforeReservationRepository
                        .existsByOrderId(1L)
        ).isTrue();

        assertThat(bookReservationRepository.findAll())
                .isEmpty();

        assertThat(redisTemplate.opsForValue().get(stockKey))
                .isEqualTo("100");
    }


    @Test
    void 취소요청이_먼저_도착하면_뒤늦은_예약요청은_거부된다() {

        // given
        BookReserveCancelDTO cancelRequest =
                new BookReserveCancelDTO(REQUEST_ID);

        bookService.cancelReserve(cancelRequest);

        BookReserveDTO reserveRequest = new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(bookId, 5L))
        );

        // when & then
        assertThatThrownBy(
                () -> bookService.tryReserve(reserveRequest)
        ).isInstanceOf(IllegalStateException.class);

        assertThat(bookReservationRepository.findAll())
                .isEmpty();

        assertThat(redisTemplate.opsForValue().get(stockKey))
                .isEqualTo("100");

        assertThat(cancelRequestBeforeReservationRepository.findAll())
                .hasSize(1);
    }


    @Test
    void 예약이_없는_주문에_취소요청이_여러번_도착해도_한번만_저장된다() {

        // given
        BookReserveCancelDTO request =
                new BookReserveCancelDTO(REQUEST_ID);

        // when
        bookService.cancelReserve(request);
        bookService.cancelReserve(request);
        bookService.cancelReserve(request);

        // then
        assertThat(cancelRequestBeforeReservationRepository.findAll())
                .hasSize(1);

        assertThat(bookReservationRepository.findAll())
                .isEmpty();

        assertThat(redisTemplate.opsForValue().get(stockKey))
                .isEqualTo("100");
    }


    @Test
    void 예약_성공후_취소요청이_도착하면_재고가_복원된다() {

        // given
        BookReserveDTO reserveRequest = new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(bookId, 5L))
        );

        bookService.tryReserve(reserveRequest);

        assertThat(redisTemplate.opsForValue().get(stockKey))
                .isEqualTo("95");

        BookReserveCancelDTO cancelRequest =
                new BookReserveCancelDTO(REQUEST_ID);

        // when
        bookService.cancelReserve(cancelRequest);

        // then
        BookReservation reservation =
                bookReservationRepository.findAllByRequestId(REQUEST_ID)
                        .get(0);

        assertThat(reservation.getStatus())
                .isEqualTo(BookReservation.BookReservationStatus.CANCELLED);

        assertThat(redisTemplate.opsForValue().get(stockKey))
                .isEqualTo("100");

        assertThat(cancelRequestBeforeReservationRepository.findAll())
                .isEmpty();
    }


    @Test
    void 예약_성공후_취소요청이_여러번_도착해도_재고는_한번만_복원된다() {

        // given
        BookReserveDTO reserveRequest = new BookReserveDTO(
                REQUEST_ID,
                List.of(new BookReserveDTO.ReserveItem(bookId, 5L))
        );

        bookService.tryReserve(reserveRequest);

        assertThat(redisTemplate.opsForValue().get(stockKey))
                .isEqualTo("95");

        BookReserveCancelDTO cancelRequest =
                new BookReserveCancelDTO(REQUEST_ID);

        // when
        bookService.cancelReserve(cancelRequest);
        bookService.cancelReserve(cancelRequest);
        bookService.cancelReserve(cancelRequest);

        // then
        BookReservation reservation =
                bookReservationRepository.findAllByRequestId(REQUEST_ID)
                        .get(0);

        assertThat(reservation.getStatus())
                .isEqualTo(BookReservation.BookReservationStatus.CANCELLED);

        assertThat(redisTemplate.opsForValue().get(stockKey))
                .isEqualTo("100");

        assertThat(cancelRequestBeforeReservationRepository.findAll())
                .isEmpty();
    }

}
