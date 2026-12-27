package com.example.order.cancelRequest;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "cancel_requests")
public class CancelRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private LocalDateTime cancelTime;

    private CancelRequest () {}

    public static CancelRequest create(Long orderId) {
        CancelRequest cancelRequest = new CancelRequest();
        cancelRequest.orderId = orderId;
        cancelRequest.cancelTime = LocalDateTime.now();
        return cancelRequest;
    }

}
