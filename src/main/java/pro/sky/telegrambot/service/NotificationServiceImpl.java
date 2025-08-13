
package pro.sky.telegrambot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.repository.NotificationTaskRepository;
import pro.sky.telegrambot.service.NotificationService;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationServiceImpl implements NotificationService {

    private static final Logger logger = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationTaskRepository notificationTaskRepository;


    public NotificationServiceImpl(NotificationTaskRepository notificationTaskRepository) {
        this.notificationTaskRepository = notificationTaskRepository;
    }

    @Override
    public NotificationTask save(long chatId, String text, LocalDateTime dateTime) {
        logger.debug("Создание новой задачи напоминания: chatId={}, text={}, dateTime={}", chatId, text, dateTime);
        NotificationTask task = new NotificationTask(chatId, text, dateTime);
        NotificationTask savedTask = notificationTaskRepository.save(task);
        logger.info("Напоминание сохранено в БД: {}", savedTask);
        return savedTask;
    }

    @Override
    public List<NotificationTask> findByNotificationDateTime(LocalDateTime dateTime) {
        logger.debug("Поиск напоминаний по дате и времени: {}", dateTime);
        List<NotificationTask> tasks = notificationTaskRepository.findByNotificationDateTime(dateTime);
        logger.debug("Найдено {} напоминаний для времени {}", tasks.size(), dateTime);
        return tasks;
    }
}