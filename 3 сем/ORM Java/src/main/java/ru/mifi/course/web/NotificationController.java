package ru.mifi.course.web;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.NotificationDto;
import ru.mifi.course.dto.NotificationRequest;
import ru.mifi.course.service.NotificationService;

@RestController
@RequestMapping("/api")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/users/{userId}/notifications")
    public List<NotificationDto> listByUser(@PathVariable Long userId) {
        return notificationService.listByUser(userId);
    }

    @PostMapping("/users/{userId}/notifications")
    public ResponseEntity<NotificationDto> create(@PathVariable Long userId,
                                                  @Valid @RequestBody NotificationRequest request) {
        NotificationDto created = notificationService.create(userId, request.message());
        return ResponseEntity.created(URI.create("/api/notifications/" + created.id())).body(created);
    }

    @PutMapping("/notifications/{id}/read")
    public NotificationDto markRead(@PathVariable Long id) {
        return notificationService.markRead(id);
    }
}
