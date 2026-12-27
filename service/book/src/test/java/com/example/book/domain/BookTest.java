package com.example.book.domain;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;




class BookTest {

    @Test
    void reserve() {
        Book book = Book.create(10L, 10000L);

        book.reserve(5L);

        Assertions.assertThat(book.getReservedQuantity()).isEqualTo(5L);
    }

    @Test
    void confirm() {
        Book book = Book.create(10L, 10000L);
        book.reserve(5L);

        book.confirm(5L);

        Assertions.assertThat(book.getReservedQuantity()).isEqualTo(0L);
        Assertions.assertThat(book.getQuantity()).isEqualTo(5L);

    }

    @Test
    void cancel() {
        Book book = Book.create(10L, 10000L);
        book.reserve(5L);

        book.cancel(5L);
        Assertions.assertThat(book.getReservedQuantity()).isEqualTo(0L);
    }
}