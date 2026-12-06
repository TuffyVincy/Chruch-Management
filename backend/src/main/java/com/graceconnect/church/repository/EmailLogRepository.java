package com.graceconnect.church.repository;

import com.graceconnect.church.model.EmailLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {

    Page<EmailLog> findAllByOrderBySentAtDesc(Pageable pageable);

    boolean existsByRecipientEmailAndOccasionAndSentAtBetween(
            String recipientEmail, String occasion, LocalDateTime start, LocalDateTime end);

    @Query("SELECT e.recipientEmail, e.occasion FROM EmailLog e WHERE e.sentAt BETWEEN :start AND :end")
    List<Object[]> findSentEmailAndOccasionBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}

