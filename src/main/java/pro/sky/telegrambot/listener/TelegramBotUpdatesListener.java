package pro.sky.telegrambot.listener;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.repository.NotificationTaskRepository;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class TelegramBotUpdatesListener {

    private static final Logger logger = LoggerFactory.getLogger(TelegramBotUpdatesListener.class);
    private static final String START_COMMAND = "/start";

    private static final Pattern REMINDER_PATTERN = Pattern.compile("(\\d{2}\\.\\d{2}\\.\\d{4}\\s\\d{2}:\\d{2})(\\s+)(.+)");

    private TelegramBot telegramBot;
    private final NotificationTaskRepository notificationTaskRepository;

    public TelegramBotUpdatesListener(TelegramBot telegramBot,
                                      NotificationTaskRepository notificationTaskRepository) {
        logger.info("Создание бина TelegramBotUpdatesListener");
        this.telegramBot = telegramBot;
        this.notificationTaskRepository = notificationTaskRepository;
        logger.info("Бин TelegramBotUpdatesListener создан.");
    }

    @PostConstruct
    public void registerListener() {
        logger.info("Попытка зарегистрировать Telegram Bot listener...");
        telegramBot.setUpdatesListener(updates -> {
            try {
                process(updates);
            } catch (Exception e) {
                logger.error("Ошибка при обработке апдейтов: ", e);
            }

            return UpdatesListener.CONFIRMED_UPDATES_ALL;
        });
        logger.info("Telegram Bot listener зарегистрирован.");
    }

    public int process(List<Update> updates) {
        for (Update update : updates) {
            logger.debug("Получен апдейт: {}", update);


            if (update.message() != null && update.message().text() != null) {
                String messageText = update.message().text();
                Long chatId = update.message().chat().id();


                if (START_COMMAND.equals(messageText)) {
                    String welcomeMessage = "Привет! Я бот для напоминаний. Отправь мне сообщение в формате: ДД.ММ.ГГГГ ЧЧ:ММ Текст напоминания";
                    SendMessage sendMessage = new SendMessage(chatId, welcomeMessage);
                    telegramBot.execute(sendMessage);
                    logger.info("Отправлено приветственное сообщение в чат {}", chatId);

                } else {

                    handleReminder(chatId, messageText);
                }
            }
        }
        return UpdatesListener.CONFIRMED_UPDATES_ALL;
    }

    private void handleReminder(Long chatId, String messageText) {
        Matcher matcher = REMINDER_PATTERN.matcher(messageText);

        if (matcher.matches()) {
            try {
                String dateTimeString = matcher.group(1);
                String reminderText = matcher.group(3);


                LocalDateTime notificationDateTime = LocalDateTime.parse(
                        dateTimeString,
                        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                );


                NotificationTask task = new NotificationTask(chatId, reminderText, notificationDateTime);
                notificationTaskRepository.save(task);


                String confirmationMessage = "Напоминание запланировано: " + reminderText + " на " + dateTimeString;
                SendMessage sendMessage = new SendMessage(chatId, confirmationMessage);
                telegramBot.execute(sendMessage);
                logger.info("Напоминание сохранено для чата {}: {}", chatId, task);

            } catch (DateTimeParseException e) {
                logger.warn("Ошибка парсинга даты/времени в сообщении: {}", messageText, e);
                sendErrorMessage(chatId, "Ошибка формата даты/времени. Используйте ДД.ММ.ГГГГ ЧЧ:ММ");
            } catch (Exception e) {
                logger.error("Ошибка при сохранении напоминания из сообщения: {}", messageText, e);
                sendErrorMessage(chatId, "Произошла ошибка при сохранении напоминания.");
            }
        } else {

            logger.info("Получено сообщение, не являющееся командой или напоминанием: {}", messageText);

            sendErrorMessage(chatId, "Я понимаю команду /start и напоминания в формате: ДД.ММ.ГГГГ ЧЧ:ММ Текст");
        }
    }

    private void sendErrorMessage(Long chatId, String errorMessage) {
        SendMessage sendMessage = new SendMessage(chatId, errorMessage);
        telegramBot.execute(sendMessage);
    }
}

