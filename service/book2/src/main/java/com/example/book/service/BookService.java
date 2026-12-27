package com.example.book.service;

import com.example.book.cancelRequest.CancelRequestBeforeReservation;
import com.example.book.cancelRequest.CancelRequestBeforeReservationRepository;
import com.example.book.domain.Book;
import com.example.book.domain.BookReservation;
import com.example.book.repository.BookRedisRepository;
import com.example.book.repository.BookRepository;
import com.example.book.repository.BookReservationRepository;
import com.example.book.repository.dto.RedisReserveResult;
import com.example.book.service.dto.BookReserveCancelDTO;
import com.example.book.service.dto.BookReserveConfirmDTO;
import com.example.book.service.dto.BookReserveDTO;
import com.example.book.service.dto.BookReserveResultDTO;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BookService {

    private final BookRepository bookRepository;
    private final BookReservationRepository bookReservationRepository;
    private final BookRedisRepository bookRedisRepository;
    private final CancelRequestBeforeReservationRepository cancelRequestBeforeReservationRepository;

    @Transactional
    public BookReserveResultDTO tryReserve(BookReserveDTO bookReserveDTO) {

        if (cancelRequestBeforeReservationRepository.existsByOrderId(Long.valueOf(bookReserveDTO.requestId()))) {
            throw new IllegalStateException("이미 취소됐습니다.");
            //예외 처리 해야한다. 모종의 이유로 늦게 도착하여 order서버가 이미 cancel처리했고, reserve가 늦게 도착한 상황이다.
            //reserve는 예외를 터트려 취소해야한다.
        }

        List<BookReservation> result = bookReservationRepository.findAllByRequestId(bookReserveDTO.requestId());

        if (!result.isEmpty()) {
            long totalPrice = result.stream().mapToLong(BookReservation::getReservedPrice).sum();
            return new BookReserveResultDTO(totalPrice);
        }

        Long totalPrice = 0L;
        List<ReservedRedisBook> reservedBookList = new ArrayList<>();

        try {
            for (BookReserveDTO.ReserveItem item : bookReserveDTO.items()) {
                Long price = reserveRedis(item.bookId(), item.reserveQuantity());
                reservedBookList.add(new ReservedRedisBook(item.bookId(), item.reserveQuantity()));

                bookReservationRepository.save(
                        BookReservation.create(
                                bookReserveDTO.requestId(),
                                item.bookId(),
                                item.reserveQuantity(),
                                price
                        )
                );

                totalPrice += price;

            }

            return new BookReserveResultDTO(totalPrice);
        } catch (Exception e) {

            compensateRedis(reservedBookList);
            throw e;

        }
    }

    @Transactional
    public void confirmReservePessimistic(BookReserveConfirmDTO bookReserveConfirmDTO) {

        List<BookReservation> result = bookReservationRepository.findAllByRequestId(bookReserveConfirmDTO.requestId());

        if (result.isEmpty()) {
            throw new RuntimeException("예약된 정보가 없어요.");
        }

        boolean alreadyConfirmed = result.stream().allMatch(
                item -> item.getStatus() == BookReservation.BookReservationStatus.CONFIRMED
        );

        if (alreadyConfirmed) {
            System.out.println("이미 확정됐어요.");
            return;
        }

        //#####데드락 방지용#####
        List<BookReservation> reservations = result.stream()
                .sorted(Comparator.comparing(BookReservation::getBookId))
                .toList();

        for (BookReservation reservation : reservations) {
            Book book = bookRepository.findByIdForUpdate(reservation.getBookId()).orElseThrow(
                    () -> new RuntimeException("해당하는 책이 없어요.")
            );
            book.confirm(reservation.getReservedQuantity());
            reservation.confirm();

            bookRepository.save(book);
            bookReservationRepository.save(reservation);
        }

    }

    @Transactional
    public void confirmReserveAtomicUpdate(BookReserveConfirmDTO bookReserveConfirmDTO) {

        List<BookReservation> result = bookReservationRepository.findAllByRequestId(bookReserveConfirmDTO.requestId());

        if (result.isEmpty()) {
            throw new RuntimeException("예약된 정보가 없어요.");
        }

        boolean alreadyConfirmed = result.stream().allMatch(
                item -> item.getStatus() == BookReservation.BookReservationStatus.CONFIRMED
        );

        if (alreadyConfirmed) {
            System.out.println("이미 확정됐어요.");
            return;
        }

        //#####데드락 방지용#####
        List<BookReservation> reservations = result.stream()
                .sorted(Comparator.comparing(BookReservation::getBookId))
                .toList();


        for (BookReservation reservation : reservations) {

            int updated = bookRepository.decreaseQuantity(reservation.getBookId(), reservation.getReservedQuantity());

            if (updated == 0) {
                throw new RuntimeException("confirm을 실패했습니다. cf. failurl에서 3회 재시도 후에 안되면 결제 취소로 진행. " +
                        "실패 이유는 디비연결 종료말고는 상상되지 않는다.");
            }
            reservation.confirm();

            bookReservationRepository.save(reservation);

        }

    }

    @Transactional
    public void cancelReserve(BookReserveCancelDTO bookReserveCancelDTO) {
        //###########################################
        //15분이 지난 예약들은 Order서버의 배치 처리를 통해 자동취소한다.
        //###########################################
        List<BookReservation> result = bookReservationRepository.findAllByRequestId(bookReserveCancelDTO.requestId());

        if (result.isEmpty()) {

            checkAndSaveCancelRequestBeforeReservation(Long.valueOf(bookReserveCancelDTO.requestId()));
            return;
            //아주 중요한 조건분기다.
            //Order에서 reserve가 실패하면 cancel요청을 보내올텐데 cancel이 먼저 book서버에 도착할 수도 있다.
            //그럴 때면 이 요청을 무시하면 안된다. 그 요청을 저장하고 추후 들어올 reserve를 요청거부해야하기 때문이다.
            //지금 이 분기가 바로 그 경우다. result가 없으면 이상한 요청이 아니고 위의 경우가 발생한 것이다.
            //중요한 것은 reserve메서드에서도 이 경우라면 reserve를 거부하는 것이다.
        }

        boolean alreadyCancelled = result.stream().allMatch(
                item -> item.getStatus() == BookReservation.BookReservationStatus.CANCELLED
        );

        if (alreadyCancelled) {
            System.out.println("이미 취소됐어요.");
            return;
        }

        for (BookReservation reservation : result) {
            bookRedisRepository.cancel(reservation.getBookId(), reservation.getReservedQuantity());
            reservation.cancel();
            bookReservationRepository.save(reservation);
        }

    }


    private Long reserveRedis(Long bookId, Long quantity) {

        Book book = bookRepository.findById(bookId).orElseThrow(
                () -> new RuntimeException("해당하는 책이 없어요.")
        );      //책 재고를 위한 조회.

        RedisReserveResult result = bookRedisRepository.reserve(bookId, quantity);

        if (result == RedisReserveResult.SUCCESS) {
            return book.getPrice() * quantity;
        }

        if (result == RedisReserveResult.OUT_OF_STOCK) {
            throw new RuntimeException("재고가 부족해요. bookId = " + bookId);
        }

        RedisReserveResult result1 = bookRedisRepository.initAndReserve(bookId, book.getQuantity(), quantity);

        if (result1 == RedisReserveResult.SUCCESS) {
            System.out.println("redis예약에 성공했어요.");
            return book.getPrice() * quantity;
        }

        if (result1 == RedisReserveResult.OUT_OF_STOCK) {
            throw new RuntimeException("재고가 부족해요. bookId = " + bookId);
        }

        throw new RuntimeException("redis예약에 실패했어요.");

    }

    private void compensateRedis(List<ReservedRedisBook> reservedRedisBooks) {
        for (ReservedRedisBook reservedRedisBook : reservedRedisBooks) {
            bookRedisRepository.cancel(reservedRedisBook.bookId(), reservedRedisBook.quantity());
        }
    }

    private record ReservedRedisBook(Long bookId, Long quantity) {}

    private void checkAndSaveCancelRequestBeforeReservation(Long orderId) {
        if (cancelRequestBeforeReservationRepository.existsByOrderId(orderId)) {
            return;     //멱등
        }

        cancelRequestBeforeReservationRepository.save(
                CancelRequestBeforeReservation.create(orderId)
        );
    }

}
