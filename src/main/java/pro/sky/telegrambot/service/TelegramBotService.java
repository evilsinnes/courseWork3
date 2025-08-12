package pro.sky.telegrambot.service;


import com.pengrad.telegrambot.TelegramException;
import com.pengrad.telegrambot.model.request.ParseMode;

import com.pengrad.telegrambot.request.GetUpdates;
import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.repository.NotificationTaskRepository;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramBotService implements UpdatesListener {

    private final TelegramBot telegramBot;
    private final NotificationTaskRepository notificationTaskRepository;

    private static final Pattern NOTIFICATION_PATTERN = Pattern.compile(
            "(\\d{2}\\.\\d{2}\\.\\d{4}\\s\\d{2}:\\d{2})\\s(.+)"
    );
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    @PostConstruct
    public void init() {
        try {
            log.info("Initializing Telegram Bot with token: {}", telegramBot.getToken());

            // Очистка предыдущих listener'ов
            telegramBot.removeGetUpdatesListener();

            // Очистка очереди обновлений
            clearPendingUpdates();

            // Установка listener'а
            telegramBot.setUpdatesListener(this, this::handleException);

            log.info("Bot successfully initialized and listening for updates");
        } catch (Exception e) {
            log.error("Failed to initialize bot", e);
        }
    }

    private void clearPendingUpdates() {
        try {
            List<Update> updates = telegramBot.execute(new GetUpdates().limit(100)).updates();
            if (!updates.isEmpty()) {
                int lastUpdateId = updates.get(updates.size() - 1).updateId();
                telegramBot.execute(new GetUpdates().offset(lastUpdateId + 1));
                log.info("Cleared {} pending updates", updates.size());
            }
        } catch (Exception e) {
            log.warn("Error while clearing pending updates", e);
        }
    }

    private void handleException(TelegramException e) {
        log.error("Telegram API error:", e);
    }

    @Override
    public int process(List<Update> updates) {
        try {
            updates.forEach(this::processUpdate);
            return CONFIRMED_UPDATES_ALL; // Подтверждаем обработку всех updates
        } catch (Exception e) {
            log.error("Error processing updates", e);
            return CONFIRMED_UPDATES_NONE; // В случае ошибки не подтверждаем ни один update
        }
    }

    private void processUpdate(Update update) {
        if (update == null || update.message() == null) {
            log.warn("Received null update or message");
            return;
        }

        Long chatId = update.message().chat().id();
        String text = update.message().text();

        if (text == null) {
            log.warn("Received message without text from chatId: {}", chatId);
            return;
        }

        log.info("Processing message from chatId={}: {}", chatId, text);

        try {
            switch (text) {
                case "/start":
                    handleStartCommand(chatId);
                    break;
                case "/help":
                    handleHelpCommand(chatId);
                    break;
                default:
                    handleNotificationInput(chatId, text);
            }
        } catch (Exception e) {
            log.error("Error processing message from chatId: {}", chatId, e);
            sendMessage(chatId, "Произошла ошибка при обработке вашего запроса. Попробуйте позже.");
        }
    }

    private void handleStartCommand(Long chatId) {
        log.info("Handling /start command for chatId: {}", chatId);
        String welcomeMessage = """
            🎉 Добро пожаловать в бот-напоминалку! 🎉
            
            Я помогу вам не забыть о важных делах.
            
            Чтобы создать напоминание, отправьте сообщение в формате:
            <b>ДД.ММ.ГГГГ ЧЧ:ММ Текст напоминания</b>
            
            Например:
            <code>31.12.2023 23:59 Встретить Новый Год</code>
            
            Используйте /help для просмотра доступных команд.
            """;
        SendResponse response = sendMessage(chatId, welcomeMessage);
        if (!response.isOk()) {
            log.error("Failed to send /start response: {}", response.description());
        }
    }

    private void handleHelpCommand(Long chatId) {
        String helpMessage = """
            📝 <b>Доступные команды:</b>
            
            /start - Начало работы с ботом
            /help - Показать эту справку
            
            📅 <b>Формат напоминания:</b>
            <code>ДД.ММ.ГГГГ ЧЧ:ММ Текст напоминания</code>
            
            Пример:
            <code>15.08.2023 09:00 Поздравить с Днем Рождения</code>
            
            ⏰ Бот будет присылать напоминания в указанное время.
            """;
        sendMessage(chatId, helpMessage);
    }

    private void handleNotificationInput(Long chatId, String text) {
        Matcher matcher = NOTIFICATION_PATTERN.matcher(text);
        if (!matcher.matches()) {
            sendMessage(chatId, """
                ❌ Неправильный формат сообщения.
                
                Используйте: <b>ДД.ММ.ГГГГ ЧЧ:ММ Текст напоминания</b>
                
                Пример:
                <code>01.01.2023 12:00 Поздравить с Новым Годом</code>
                """);
            return;
        }

        try {
            LocalDateTime notificationDateTime = parseDateTime(matcher.group(1));
            String message = matcher.group(2).trim();

            validateNotificationDateTime(chatId, notificationDateTime);

            NotificationTask task = new NotificationTask();
            task.setChatId(chatId);
            task.setMessage(message);
            task.setNotificationDateTime(notificationDateTime);

            notificationTaskRepository.save(task);
            sendMessage(chatId, String.format("""
                ✅ Напоминание успешно создано!
                
                ⏰ <b>Время:</b> %s
                📝 <b>Текст:</b> %s
                """,
                    notificationDateTime.format(DATE_TIME_FORMATTER),
                    message));
        } catch (DateTimeParseException e) {
            sendMessage(chatId, """
                ❌ Ошибка в формате даты и времени.
                
                Используйте: <b>ДД.ММ.ГГГГ ЧЧ:ММ</b>
                Пример: <code>31.12.2023 23:59</code>
                """);
        } catch (IllegalArgumentException e) {
            sendMessage(chatId, e.getMessage());
        }
    }

    private LocalDateTime parseDateTime(String dateTimeString) throws DateTimeParseException {
        return LocalDateTime.parse(dateTimeString, DATE_TIME_FORMATTER);
    }

    private void validateNotificationDateTime(Long chatId, LocalDateTime dateTime) {
        LocalDateTime now = LocalDateTime.now();

        if (dateTime.isBefore(now)) {
            throw new IllegalArgumentException("""
                ❌ Нельзя установить напоминание в прошлом!
                
                Укажите будущую дату и время.
                """);
        }

        if (dateTime.isAfter(now.plusYears(1))) {
            throw new IllegalArgumentException("""
                ❌ Нельзя установить напоминание более чем на год вперед!
                
                Пожалуйста, выберите дату в пределах следующего года.
                """);
        }
    }

    @Scheduled(cron = "0 * * * * *") // Каждую минуту в 0 секунд
    public void sendScheduledNotifications() {
        LocalDateTime currentTime = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        log.debug("Checking for notifications at {}", currentTime);

        List<NotificationTask> tasks = notificationTaskRepository
                .findAllByNotificationDateTime(currentTime);

        if (tasks.isEmpty()) {
            log.debug("No notifications found for {}", currentTime);
            return;
        }

        log.info("Found {} notifications to send", tasks.size());
        tasks.forEach(task -> {
            String notificationText = String.format("""
                🔔 <b>Напоминание!</b> 🔔
                
                %s
                """, task.getMessage());

            SendResponse response = sendMessage(task.getChatId(), notificationText);
            if (response.isOk()) {
                notificationTaskRepository.delete(task);
                log.info("Notification sent to chatId: {}", task.getChatId());
            } else {
                log.error("Failed to send notification to chatId: {}. Error: {}",
                        task.getChatId(), response.description());
            }
        });
    }

    private SendResponse sendMessage(Long chatId, String text) {
        SendMessage message = new SendMessage(chatId, text)
                .parseMode(ParseMode.HTML)
                .disableWebPagePreview(true);

        try {
            return telegramBot.execute(message);
        } catch (Exception e) {
            log.error("Failed to send message to chatId: {}", chatId, e);
            return null;
        }
    }
}