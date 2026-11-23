package ru.mifi.course.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.NotificationDto;
import ru.mifi.course.entity.Notification;
import ru.mifi.course.entity.User;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.NotificationRepository;
import ru.mifi.course.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    public List<NotificationDto> listByUser(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(NotificationService::toDto)
                .toList();
    }

    @Transactional
    public NotificationDto create(Long userId, String message) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь с id " + userId + " не найден"));
        Notification saved = notificationRepository.save(
                new Notification(user, message, false, LocalDateTime.now()));
        return toDto(saved);
    }

    @Transactional
    public NotificationDto markRead(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Уведомление с id " + id + " не найдено"));
        notification.setRead(true);
        return toDto(notification);
    }

    private static NotificationDto toDto(Notification notification) {
        return new NotificationDto(notification.getId(), notification.getMessage(),
                notification.isRead(), notification.getCreatedAt());
    }
}
