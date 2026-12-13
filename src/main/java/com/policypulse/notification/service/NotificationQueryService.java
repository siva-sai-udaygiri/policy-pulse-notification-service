package com.policypulse.notification.service;

import com.policypulse.notification.api.NotificationView;
import com.policypulse.notification.domain.NotificationStatus;
import com.policypulse.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationQueryService {
    private final NotificationRepository repository;
    public NotificationQueryService(NotificationRepository repository) { this.repository = repository; }

    public NotificationView get(long id) {
        if (id < 1) throw new IllegalArgumentException("id must be positive");
        return NotificationView.from(repository.findById(id).orElseThrow(NotificationNotFoundException::new));
    }

    public Page<NotificationView> history(Long customerId, NotificationStatus status, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (customerId != null && customerId < 1)) {
            throw new IllegalArgumentException("Use page >= 0, size 1..100, and a positive customerId");
        }
        return repository.search(customerId, status,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))).map(NotificationView::from);
    }
}
