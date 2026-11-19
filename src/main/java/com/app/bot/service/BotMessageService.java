package com.app.bot.service;

import com.app.bot.client.TelegramClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
public class BotMessageService {

    private final TelegramClient telegramClient;
    private final SoundCloudService soundCloudService;

    public BotMessageService(TelegramClient telegramClient, SoundCloudService soundCloudService) {
        this.telegramClient = telegramClient;
        this.soundCloudService = soundCloudService;
    }

    public Mono<Void> handleTextMessage(Long chatId, String text) {
        if (text == null || text.isBlank()) {
            return Mono.empty();
        }

        String trimmedText = text.trim();

        if ("/start".equals(trimmedText)) {
            return telegramClient.sendMainMenu(chatId, "Welcome! Please choose an option below:").then();
        }

        if ("Help".equalsIgnoreCase(trimmedText)) {
            return telegramClient.sendMessage(chatId, "Tap Download or send a SoundCloud track link directly.").then();
        }

        if ("Download".equalsIgnoreCase(trimmedText)) {
            return telegramClient.sendMessage(chatId, "Please send a SoundCloud link.").then();
        }

        if (trimmedText.contains("soundcloud.com")) {
            return telegramClient.sendMessage(chatId, "⏳ Checking SoundCloud link...")
                    .flatMap(ignored -> Mono.fromCallable(() -> soundCloudService.getDirectAudioUrl(trimmedText))
                            .subscribeOn(Schedulers.boundedElastic()))
                    .flatMap(optionalUrl -> {
                        if (optionalUrl.isPresent()) {
                            return telegramClient.sendAudio(chatId, optionalUrl.get(), "🎵 Downloaded from SoundCloud")
                                    .then();
                        } else {
                            return telegramClient.sendMessage(chatId, "❌ Could not extract the audio right now. Please try again later.")
                                    .then();
                        }
                    });
        }

        return telegramClient.sendMessage(chatId, "Please send a valid SoundCloud link.").then();
    }
}