package pro.sky.telegrambot.scheduler;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.SendMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.repository.NotificationTaskRepository;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class NotificationSchedulerService {

    private static final Logger logger = LoggerFactory.getLogger(NotificationSchedulerService.class);

    private final NotificationTaskRepository notificationTaskRepository;
    private final TelegramBot telegramBot;

    public NotificationSchedulerService(NotificationTaskRepository notificationTaskRepository,
                                        TelegramBot telegramBot) {
        this.notificationTaskRepository = notificationTaskRepository;
        this.telegramBot = telegramBot;
    }

    /**
     * Метод, выполняющийся по расписанию каждую минуту в 00 секунд.
     * Ищет задачи на текущую минуту и отправляет уведомления.
     */
    @Scheduled(cron = "0 0/1 * * * *") // Запуск в 00 секунд каждой минуты
    public void sendNotifications() {
        logger.info("Запуск задачи отправки уведомлений");

        // Получаем текущее время, "обрезанное" до минут
        LocalDateTime currentMinute = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        logger.debug("Поиск задач для времени: {}", currentMinute);

        // Ищем задачи в БД
        List<NotificationTask> tasksToSend = notificationTaskRepository.findAllByNotificationDateTime(currentMinute);

        if (tasksToSend.isEmpty()) {
            logger.debug("Нет задач для отправки в это время.");
            return;
        }

        logger.info("Найдено {} задач(и) для отправки.", tasksToSend.size());

        // Отправляем уведомления
        for (NotificationTask task : tasksToSend) {
            try {
                Long chatId = task.getChatId();
                String messageText = task.getMessage();

                SendMessage message = new SendMessage(chatId, "Напоминание: " + messageText);
                var response = telegramBot.execute(message);

                if (response.isOk()) {
                    logger.info("Уведомление успешно отправлено в чат {}: {}", chatId, messageText);
                } else {
                    logger.error("Ошибка отправки уведомления в чат {}: {}. Код ошибки: {}, Описание: {}",
                            chatId, messageText, response.errorCode(), response.description());
                }
            } catch (Exception e) {
                logger.error("Неожиданная ошибка при отправке уведомления для задачи {}: {}", task.getId(), e.getMessage(), e);
                // Можно добавить логику повторной попытки или пометки задачи как ошибочной
            }
        }
    }
}
