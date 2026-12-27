package com.example.book.cancelRequest;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CancelRequestBeforeReservationRepository extends JpaRepository<CancelRequestBeforeReservation, Long> {

    boolean existsByOrderId(Long orderId);

}
