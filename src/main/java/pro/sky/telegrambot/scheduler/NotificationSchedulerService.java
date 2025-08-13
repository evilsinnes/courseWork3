package pro.sky.telegrambot.scheduler;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.SendMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.service.NotificationService;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class NotificationSchedulerService {

    private static final Logger logger = LoggerFactory.getLogger(NotificationSchedulerService.class);

    private NotificationService notificationService;
    private final TelegramBot telegramBot;

    public NotificationSchedulerService(NotificationService notificationService,
                                        TelegramBot telegramBot) {
        this.notificationService = notificationService;;
        this.telegramBot = telegramBot;
    }


    @Scheduled(cron = "0 0/1 * * * *")
    public void sendNotifications() {
        logger.info("Запуск задачи отправки уведомлений");


        LocalDateTime currentMinute = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        logger.debug("Поиск задач для времени: {}", currentMinute);


        List<NotificationTask> tasksToSend =  notificationService.findByNotificationDateTime(currentMinute);

        if (tasksToSend.isEmpty()) {
            logger.debug("Нет задач для отправки в это время.");
            return;
        }

        logger.info("Найдено {} задач(и) для отправки.", tasksToSend.size());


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

            }
        }
    }
}
