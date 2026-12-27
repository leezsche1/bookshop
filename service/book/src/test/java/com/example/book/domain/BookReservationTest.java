package com.example.book.domain;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import static com.example.book.domain.BookReservation.BookReservationStatus.CANCELLED;
import static com.example.book.domain.BookReservation.BookReservationStatus.CONFIRMED;
import static org.junit.jupiter.api.Assertions.*;


class BookReservationTest {

    @Test
    void confirm() {
        BookReservation bookReservation = BookReservation.of(String.valueOf(1), 1L, 5L, 50000L);

        bookReservation.confirm();

        Assertions.assertThat(bookReservation.getStatus()).isEqualTo(CONFIRMED);
    }

    @Test
    void cancel() {
        BookReservation bookReservation = BookReservation.of(String.valueOf(1), 1L, 5L, 50000L);

        bookReservation.cancel();

        Assertions.assertThat(bookReservation.getStatus()).isEqualTo(CANCELLED);

    }

}