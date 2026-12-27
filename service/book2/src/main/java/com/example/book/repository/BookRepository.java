package com.example.book.repository;

import com.example.book.domain.Book;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :bookId")
    Optional<Book> findByIdForUpdate(Long bookId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Book b
        set b.quantity = b.quantity - :quantity
        where b.id = :bookId
          and b.quantity >= :quantity
    """)
    int decreaseQuantity(Long bookId, long quantity);


}
