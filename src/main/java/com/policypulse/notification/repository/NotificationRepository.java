package com.policypulse.notification.repository;

import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.Optional;
import java.time.Instant;
import com.policypulse.notification.domain.NotificationChannel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    List<Notification> findByStatus(NotificationStatus status);

    List<Notification> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    Optional<Notification> findBySourceEventIdAndCustomerIdAndChannel(
            UUID sourceEventId, Long customerId, NotificationChannel channel);

    @Query("select n from Notification n where (:customerId is null or n.customerId = :customerId) "
            + "and (:status is null or n.status = :status)")
    Page<Notification> search(@Param("customerId") Long customerId,
                              @Param("status") NotificationStatus status, Pageable pageable);

    @Query(value = """
            SELECT * FROM notification
            WHERE status IN ('PENDING', 'FAILED') AND next_attempt_at <= CURRENT_TIMESTAMP
            ORDER BY next_attempt_at, id LIMIT 1 FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<Notification> lockNextDue();

    @Query(value = "SELECT clock_timestamp()", nativeQuery = true)
    Instant databaseTime();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notification n where n.id = :id")
    Optional<Notification> lockById(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO notification (
                source_event_id,
                customer_id,
                notification_type,
                channel,
                destination,
                subject,
                message,
                status,
                retry_count,
                created_at,
                updated_at
            )
            VALUES (
                :sourceEventId,
                :customerId,
                :notificationType,
                :channel,
                :destination,
                :subject,
                :message,
                'PENDING',
                0,
                CURRENT_TIMESTAMP,
                CURRENT_TIMESTAMP
            )
            ON CONFLICT ON CONSTRAINT
                uk_notification_event_customer_channel
            DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("sourceEventId") UUID sourceEventId,
            @Param("customerId") Long customerId,
            @Param("notificationType") String notificationType,
            @Param("channel") String channel,
            @Param("destination") String destination,
            @Param("subject") String subject,
            @Param("message") String message
    );
}
