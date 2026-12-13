package com.policypulse.notification.api;

import org.springframework.security.access.prepost.PreAuthorize;

import com.policypulse.notification.domain.NotificationStatus;
import com.policypulse.notification.service.NotificationCommandService;
import com.policypulse.notification.service.NotificationQueryService;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("denyAll()")
public class NotificationController {
    private final NotificationQueryService queries;
    private final NotificationCommandService commands;
    public NotificationController(NotificationQueryService queries, NotificationCommandService commands) {
        this.queries = queries;
        this.commands = commands;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','POLICY_MANAGER','BILLING_MANAGER','SUPPORT','READ_ONLY')")
    public Mono<Page<NotificationView>> history(@RequestParam(required = false) Long customerId,
            @RequestParam(required = false) NotificationStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return Mono.fromCallable(() -> queries.history(customerId, status, page, size)).subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','POLICY_MANAGER','BILLING_MANAGER','SUPPORT','READ_ONLY') or hasRole('SERVICE_AI_READ')")
    public Mono<NotificationView> get(@PathVariable long id) {
        return Mono.fromCallable(() -> queries.get(id)).subscribeOn(Schedulers.boundedElastic());
    }

    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAnyRole('ADMIN','SUPPORT')")
    public Mono<NotificationView> retry(@PathVariable long id) {
        return Mono.fromCallable(() -> NotificationView.from(commands.retry(id))).subscribeOn(Schedulers.boundedElastic());
    }
}
