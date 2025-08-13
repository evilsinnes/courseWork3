package pro.sky.telegrambot.service;
import pro.sky.telegrambot.model.NotificationTask;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificationService {

    NotificationTask save(long chatId, String text, LocalDateTime dateTime);

    List<NotificationTask> findByNotificationDateTime(LocalDateTime dateTime);
}
