package com.example.book.domain;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Table(name = "book")
@Getter
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long quantity;
    private Long price;
    private Long reservedQuantity;

    @Version
    private Long version;

    private Book() {
    }

    public static Book create(Long quantity, Long price) {
        Book book = new Book();
        book.quantity = quantity;
        book.price = price;
        book.reservedQuantity = 0L;
        return book;
    }

    public Long reserve(Long requestedQuantity) {
        Long reservableQuantity = quantity - reservedQuantity;

        if (reservableQuantity < requestedQuantity) {
            throw new RuntimeException("수량이 부족해요");
        }

        this.reservedQuantity += requestedQuantity;

        return price * requestedQuantity;
    }

    public void confirm(Long requestedQuantity) {
        if (this.reservedQuantity < requestedQuantity) {
            throw new RuntimeException("예약된 수량보다 주문 수량이 많아요.");
        }

        if (quantity < requestedQuantity) {
            throw new RuntimeException("수량이 부족해요.");
        }

        this.reservedQuantity -= requestedQuantity;
        this.quantity -= requestedQuantity;
    }

    public void cancel(Long requestedQuantity) {
        if (this.reservedQuantity < requestedQuantity) {
            throw new RuntimeException("예약된 수량이 부족해요");
        }

        this.reservedQuantity -= requestedQuantity;
    }
}
