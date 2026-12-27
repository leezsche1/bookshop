package com.example.book.domain;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Table(name = "book_reservations")
@Getter
public class BookReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String requestId;
    private Long bookId;
    private Long reservedQuantity;
    private Long reservedPrice;

    @Enumerated(EnumType.STRING)
    private BookReservationStatus status;

    private BookReservation() {}

    public static BookReservation create(String requestId, Long bookId, Long reservedQuantity, Long reservedPrice) {
        BookReservation bookReservation = new BookReservation();
        bookReservation.requestId = requestId;
        bookReservation.bookId = bookId;
        bookReservation.reservedQuantity = reservedQuantity;
        bookReservation.reservedPrice = reservedPrice;
        bookReservation.status = BookReservationStatus.RESERVED;
        return bookReservation;
    }

    public enum BookReservationStatus {
        RESERVED,
        CONFIRMED,
        CANCELLED,
        PENDING;
    }

    public void confirm() {
        this.status = BookReservationStatus.CONFIRMED;
    }

    public void cancel() {
        this.status = BookReservationStatus.CANCELLED;
    }

    public void pending() {
        this.status = BookReservationStatus.PENDING;
    }


}
