package com.example.book.domain;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Table(name = "books")
@Getter
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long quantity;
    private Long price;

    private Book() {}

    public static Book create(Long quantity, Long price) {
        Book book = new Book();
        book.quantity = quantity;
        book.price = price;
        return book;
    }

    public void confirm(Long requestedQuantity) {

        if (this.quantity < requestedQuantity) {
            throw new RuntimeException("수량이 부족해요.");
        }
        this.quantity -= requestedQuantity;

    }


}
