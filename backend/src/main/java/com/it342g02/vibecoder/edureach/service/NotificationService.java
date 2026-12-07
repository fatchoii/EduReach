package com.it342g02.vibecoder.edureach.service;

import com.it342g02.vibecoder.edureach.dto.NotificationDto;
import com.it342g02.vibecoder.edureach.entity.Notification;
import com.it342g02.vibecoder.edureach.entity.User;
import com.it342g02.vibecoder.edureach.exception.ResourceNotFoundException;
import com.it342g02.vibecoder.edureach.repository.NotificationRepository;
import com.it342g02.vibecoder.edureach.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AccessService access;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository, AccessService access) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.access = access;
    }

    public List<NotificationDto> findAll(Long userId) {
        List<Notification> list;
        if (userId != null) {
            list = notificationRepository.findByUserId(userId);
        } else {
            list = notificationRepository.findAll();
        }
        return list.stream().filter(e -> access.isAdmin() || access.isSelf(e.getUser())).map(this::toDto).toList();
    }

    public NotificationDto findById(Long id) {
        Notification e = get(id);
        if (!(access.isAdmin() || access.isSelf(e.getUser()))) {
            throw new ResourceNotFoundException("Notification not found with id " + id);
        }
        return toDto(e);
    }

    @Transactional
    public NotificationDto create(NotificationDto dto) {
        Notification entity = new Notification();
        access.requireAdmin();
        apply(entity, dto);
        
        Notification saved = notificationRepository.save(entity);
        return toDto(saved);
    }

    @Transactional
    public NotificationDto update(Long id, NotificationDto dto) {
        Notification entity = get(id);
        access.requireAdmin();
        apply(entity, dto);
        return toDto(notificationRepository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Notification entity = get(id);
        access.requireAdmin();
        notificationRepository.delete(entity);
    }

    private Notification get(Long id) {
        return notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id " + id));
    }

    private void apply(Notification e, NotificationDto d) {
        if (d.userId() != null) {
            e.setUser(userRepository.findById(d.userId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + d.userId())));
        }
        if (d.title() != null) {
            e.setTitle(d.title());
        }
        if (d.message() != null) {
            e.setMessage(d.message());
        }
        if (d.type() != null) {
            e.setType(d.type());
        }
        if (d.refKey() != null) {
            e.setRefKey(d.refKey());
        }
        if (d.read() != null) {
            e.setRead(d.read());
        }
    }

    private NotificationDto toDto(Notification e) {
        return new NotificationDto(
                e.getId(),
                e.getUser().getId(),
                e.getTitle(),
                e.getMessage(),
                e.getType(),
                e.getRefKey(),
                e.getRead(),
                e.getCreatedAt());
    }
}
