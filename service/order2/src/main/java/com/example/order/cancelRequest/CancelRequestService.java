package com.example.order.cancelRequest;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CancelRequestService {

    private final CancelRequestRepository cancelRequestRepository;

    @Transactional
    public void deleteCancelRequest(Long orderId) {
        cancelRequestRepository.deleteByOrderId(orderId);
    }

}
