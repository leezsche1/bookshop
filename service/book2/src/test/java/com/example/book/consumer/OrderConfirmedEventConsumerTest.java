package com.example.book.consumer;

import com.example.book.service.BookService;
import com.example.book.service.dto.BookReserveConfirmDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.BDDMockito;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class OrderConfirmedEventConsumerTest {

    @Mock
    BookService bookService;

    @Mock
    Acknowledgment ack;

    ObjectMapper objectMapper;

    OrderConfirmedEventConsumer consumer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        consumer = new OrderConfirmedEventConsumer(bookService, objectMapper);
    }

    @Test
    void consuem_정상메세지면_예약확정_처리하고_ack한다() {
        //given
        String message = """
                {
                    "orderId" : 1,
                    "memberId" : 10,
                    "totalPrice" : 30000,
                    "reservedItemList" : [
                      {
                        "bookId" : 10000,
                        "reservedQuantity" : 3
                      }
                    ]
                }
                """;

        //when
        consumer.consume(message, ack);

        //then
        verify(bookService).confirmReserveAtomicUpdate(any(BookReserveConfirmDTO.class));
        verify(ack).acknowledge();
    }

    @Test
    void consume_JSON형식이_잘못되면_ack하지않고_서비스도_호출하지_않는다() {
        //given
        String invalidMessage = """
                    {
                      "orderId" : 1,
                      "reservedItemList" :
                    }
                """;

        //when
        consumer.consume(invalidMessage, ack);

        //then
        verify(bookService, never()).confirmReserveAtomicUpdate(any());
        verify(ack, never()).acknowledge();
    }

    @Test
    void consume_서비스처리_실패하면_ack하지_않고_예외를_던진다() {
        // given
        String message = """
                {
                  "orderId": 1,
                  "memberId": 10,
                  "totalPrice": 30000,
                  "reservedItemList": [
                    {
                      "bookId": 10000,
                      "reservedQuantity": 3
                    }
                  ]
                }
                """;

        willThrow(new RuntimeException("재고 감소 실패"))
                .given(bookService)
                .confirmReserveAtomicUpdate(any(BookReserveConfirmDTO.class));

        //when & then
        assertThatThrownBy(() -> consumer.consume(message, ack))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("재고 감소 실패");

        verify(bookService).confirmReserveAtomicUpdate(any(BookReserveConfirmDTO.class));
        verify(ack, never()).acknowledge();
    }

}