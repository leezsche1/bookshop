package com.example.order.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
@Getter
public class Order {

    @Id
    public Long id;
    private Long priceAmount;
    private Long usePoint;
    private Long totalPrice;

    private Long userId;
    private LocalDateTime reservedAt;

    @Setter
    private String paymentKey;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private Order(){}

    public static Order create(Long orderId, Long priceAmount, Long usePoint, Long userId) {
        Order order = new Order();
        order.id = orderId;
        order.priceAmount = priceAmount;
        order.usePoint = usePoint;
        order.totalPrice = priceAmount - usePoint;
        order.userId = userId;
        order.reservedAt = LocalDateTime.now();
        order.status = OrderStatus.CREATED;
        return order;
    }

    public enum OrderStatus{
        CREATED,
        RESERVED,
        CANCELLED,
        CONFIRMED,
        PENDING
    }

    public void reserve() {
        if (this.status != OrderStatus.CREATED) {
            throw new IllegalStateException("예약할 수 없는 주문입니다.");
        }
        this.status = OrderStatus.RESERVED;
    }

    public void cancel() {
        if (this.status != OrderStatus.CREATED &&
                this.status != OrderStatus.RESERVED) {
            throw new IllegalStateException("취소할 수 없는 주문입니다.");
        }

        this.status = OrderStatus.CANCELLED;
    }

    public void confirm() {
        if (this.status != OrderStatus.RESERVED) {
            throw new IllegalStateException("확정할 수 없는 주문입니다.");
        }
        this.status = OrderStatus.CONFIRMED;
    }

}
