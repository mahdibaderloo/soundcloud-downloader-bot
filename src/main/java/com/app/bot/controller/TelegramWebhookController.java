package com.app.bot.controller;

import com.app.bot.client.TelegramClient;
import com.app.bot.constant.BotMessages;
import com.app.bot.dto.telegram.TelegramUpdateDto;
import com.app.bot.service.BotMessageService;
import com.app.bot.service.DownloadStateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/telegram")
public class TelegramWebhookController {

    private static final Logger log = LoggerFactory.getLogger(TelegramWebhookController.class);

    private final BotMessageService botMessageService;
    private final DownloadStateService downloadStateService;
    private final TelegramClient telegramClient;

    public TelegramWebhookController(BotMessageService botMessageService, DownloadStateService downloadStateService, TelegramClient telegramClient) {
        this.botMessageService = botMessageService;
        this.downloadStateService = downloadStateService;
        this.telegramClient = telegramClient;
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> onUpdate(@RequestBody TelegramUpdateDto update) {
        if (update == null) {
            return ResponseEntity.ok().build();
        }

        if (update.message() != null && update.message().chat() != null) {
            Long chatId = update.message().chat().id();
            String text = update.message().text();

            if (text != null && !text.isBlank()) {
                if (downloadStateService.isDownloading(chatId)) {
                    telegramClient.sendMessage(chatId, BotMessages.PLEASE_WAIT)
                            .subscribe(null, err -> log.error("Failed sending busy error to chatId={}", chatId, err));
                    return ResponseEntity.ok().build();
                }

                botMessageService.handleTextMessage(chatId, text)
                        .subscribe(null, error -> log.error("Error handling message for chatId={}", chatId, error));
            }
        } else if (update.callback_query() != null && update.callback_query().message() != null) {
            Long chatId = update.callback_query().message().chat().id();
            Integer messageId = update.callback_query().message().message_id() != null
                    ? update.callback_query().message().message_id().intValue()
                    : null;
            String data = update.callback_query().data();

            if (downloadStateService.isDownloading(chatId)) {
                telegramClient.sendMessage(chatId, BotMessages.PLEASE_WAIT)
                        .subscribe(null, err -> log.error("Failed sending busy callback error to chatId={}", chatId, err));
                return ResponseEntity.ok().build();
            }

            botMessageService.handleCallbackQuery(chatId, messageId, data)
                    .subscribe(null, error -> log.error("Error handling callback for chatId={}", chatId, error));
        }

        return ResponseEntity.ok().build();
    }
}