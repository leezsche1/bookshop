package com.example.order.cancelRequest;

import com.example.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class CancelRequestScheduler {

    private final CancelRequestRepository cancelRequestRepository;
    private final OrderService orderService;

    @Scheduled(fixedDelay = 30_000)
    public void retryCancelRequests() {

        List<CancelRequest> cancelRequests = cancelRequestRepository.findAllByCreatedAtLessThanEqual(
                LocalDateTime.now().minusSeconds(10),
                Pageable.ofSize(100)
        );

        for (CancelRequest cancelRequest : cancelRequests) {
            try{
                orderService.sendAndDeleteRequest(cancelRequest.getOrderId());
            } catch (Exception e) {
                log.error("취소 재시도 실패", e);
            }
        }
    }
}
