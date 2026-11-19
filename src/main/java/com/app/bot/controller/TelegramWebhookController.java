package com.app.bot.controller;

import com.app.bot.dto.telegram.TelegramUpdateDto;
import com.app.bot.service.BotMessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/telegram")
public class TelegramWebhookController {

    private final BotMessageService botMessageService;

    public TelegramWebhookController(BotMessageService botMessageService) {
        this.botMessageService = botMessageService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> onUpdate(@RequestBody TelegramUpdateDto update) {
        if (update != null && update.message() != null && update.message().chat() != null) {
            Long chatId = update.message().chat().id();
            String text = update.message().text();

            botMessageService.handleTextMessage(chatId, text).subscribe();
        }
        return ResponseEntity.ok().build();
    }
}