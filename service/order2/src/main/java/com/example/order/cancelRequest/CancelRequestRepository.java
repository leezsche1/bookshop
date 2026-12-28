package com.example.order.cancelRequest;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface CancelRequestRepository extends JpaRepository<CancelRequest, Long> {
    List<CancelRequest> findAllByCreatedAtLessThanEqual(
            LocalDateTime createdAt,
            Pageable pageable
    );

    void deleteByOrderId(Long orderId);
}
