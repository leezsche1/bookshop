package com.example.book.cancelRequest;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "cancel_request_before_reservations")
public class CancelRequestBeforeReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long orderId;

    private LocalDateTime cancelTime;

    public static CancelRequestBeforeReservation create(Long orderId) {
        CancelRequestBeforeReservation cancelRequestBeforeReservation = new CancelRequestBeforeReservation();
        cancelRequestBeforeReservation.orderId = orderId;
        cancelRequestBeforeReservation.cancelTime = LocalDateTime.now();
        return cancelRequestBeforeReservation;
    }
}
