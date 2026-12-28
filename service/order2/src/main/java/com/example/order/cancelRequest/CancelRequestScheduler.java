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
        //try예외처리한 이유는 첫 번째 결과값이 실패하더라도 다음 결과값들을 취소처리해야하기 떄문이다.
        //만약 try가 없다면, 첫 번째에서 예외가 발생하면 다음 반복문은 실행되지 않고 종료된다.
    }
}
