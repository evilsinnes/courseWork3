package pro.sky.telegrambot.controller;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BotTestController {

    private final TelegramBot telegramBot;

    public BotTestController(TelegramBot telegramBot) {
        this.telegramBot = telegramBot;
    }

    @GetMapping("/test-bot")
    public String testBot(@RequestParam(required = false) Long chatId) {
        if (chatId == null) {
            return "Please specify chatId parameter, e.g. /test-bot?chatId=12345";
        }

        SendResponse response = telegramBot.execute(
                new SendMessage(chatId, "Тестовое сообщение от REST API"));

        return String.format("Message to chat %s sent: %s. Error: %s",
                chatId,
                response.isOk(),
                response.description());
    }
}
