package com.app.bot.service;

import com.app.bot.client.TelegramClient;
import com.app.bot.constant.BotMessages;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@Slf4j
public class BotMessageService {

    private final TelegramClient telegramClient;
    private final SoundCloudService soundCloudService;
    private final DownloadService downloadService;
    private final DownloadStateService downloadStateService;
    private final ObjectMapper objectMapper;

    public BotMessageService(
            TelegramClient telegramClient,
            SoundCloudService soundCloudService,
            DownloadService downloadService,
            DownloadStateService downloadStateService,
            ObjectMapper objectMapper) {
        this.telegramClient = telegramClient;
        this.soundCloudService = soundCloudService;
        this.downloadService = downloadService;
        this.downloadStateService = downloadStateService;
        this.objectMapper = objectMapper;
    }

    public Mono<Void> handleTextMessage(Long chatId, String text) {
        if (text == null || text.isBlank()) {
            return Mono.empty();
        }

        String trimmedText = text.trim();
        log.info("User text message | chatId={} | text={}", chatId, trimmedText);

        if (downloadStateService.isDownloading(chatId)) {
            return telegramClient.sendMessage(chatId, BotMessages.PLEASE_WAIT).then();
        }

        if ("/start".equals(trimmedText)) {
            return telegramClient.sendMainMenu(chatId, BotMessages.START).then();
        }

        if ("Help".equalsIgnoreCase(trimmedText)) {
            return telegramClient.sendMessage(chatId, BotMessages.HELP).then();
        }

        if ("Download".equalsIgnoreCase(trimmedText)) {
            return telegramClient.sendMessage(chatId, BotMessages.DOWNLOAD).then();
        }

        if (trimmedText.contains("soundcloud.com")) {
            return startDownloadFlow(chatId, null, trimmedText);
        }

        return telegramClient.sendMessage(chatId, BotMessages.INVALID_LINK).then();
    }

    public Mono<Void> handleCallbackQuery(Long chatId, Integer messageId, String data) {
        log.info("User button click | chatId={} | messageId={} | data={}", chatId, messageId, data);

        if (downloadStateService.isDownloading(chatId)) {
            return telegramClient.sendMessage(chatId, BotMessages.PLEASE_WAIT).then();
        }

        if (data != null && data.startsWith("download:")) {
            String url = data.substring("download:".length()).trim();
            if (!url.isBlank()) {
                return startDownloadFlow(chatId, messageId, url);
            }
        }

        Mono<Void> hideButtons = (messageId != null)
                ? telegramClient.clearInlineKeyboard(chatId, messageId)
                .onErrorResume(ex -> {
                    log.warn("Failed clearing inline keyboard for chatId={}, messageId={}", chatId, messageId, ex);
                    return Mono.empty();
                })
                .then()
                : Mono.empty();

        return hideButtons.then(telegramClient.sendMainMenu(chatId, BotMessages.PLEASE_SEND_LINK).then());
    }

    private Mono<Void> startDownloadFlow(Long chatId, Integer messageId, String soundCloudUrl) {
        log.info("Start SoundCloud download | chatId={} | url={}", chatId, soundCloudUrl);

        Mono<Void> busyResponse = telegramClient.sendMessage(
                chatId,
                BotMessages.PLEASE_WAIT
        ).then();

        Mono<Void> work = Mono.defer(() -> {
            Mono<Void> removeButtonsIfNeeded = (messageId != null)
                    ? telegramClient.clearInlineKeyboard(chatId, messageId)
                    .onErrorResume(ex -> {
                        log.warn("Failed clearing inline keyboard for chatId={}, messageId={}", chatId, messageId, ex);
                        return Mono.empty();
                    })
                    .then()
                    : Mono.empty();

            return removeButtonsIfNeeded
                    .then(telegramClient.sendMessage(chatId, BotMessages.DOWNLOADING_TRACK))
                    .flatMap(statusJson -> {
                        Integer statusMessageId = extractMessageId(statusJson);
                        return downloadService.downloadAudioToTempAsync(soundCloudUrl)
                                .flatMap(result -> {
                                    if (!result.success() || result.audioFile() == null) {
                                        String msg = (result.errorMessage() != null && !result.errorMessage().isBlank())
                                                ? "❌ " + result.errorMessage()
                                                : BotMessages.CAN_NOT_DOWNLOAD;
                                        downloadService.cleanupTempDir(result.tempDir());
                                        return (statusMessageId != null)
                                                ? telegramClient.editMessageText(chatId, statusMessageId, msg)
                                                .onErrorResume(e -> Mono.empty())
                                                .then()
                                                : telegramClient.sendMessage(chatId, msg).then();
                                    }

                                    String caption = BotMessages.formatAudioCaption(result.musicName(), result.singerName(), result.duration());

                                    return telegramClient.sendAudioFile(
                                                    chatId,
                                                    result.audioFile(),
                                                    result.thumbnailFile(),
                                                    caption,
                                                    result.musicName(),
                                                    result.singerName(),
                                                    result.duration()
                                            )
                                            .doFinally(sig -> downloadService.cleanupTempDir(result.tempDir()))
                                            .flatMap(sent -> {
                                                if (statusMessageId != null) {
                                                    return telegramClient
                                                            .editMessageText(chatId, statusMessageId, BotMessages.DOWNLOAD_SUCCESS)
                                                            .onErrorResume(ex -> Mono.empty())
                                                            .then();
                                                }
                                                return Mono.empty();
                                            })
                                            .onErrorResume(ex -> {
                                                log.error("Failed sending audio file to chatId={}", chatId, ex);
                                                downloadService.cleanupTempDir(result.tempDir());
                                                return telegramClient.sendMessage(chatId, BotMessages.ERROR_SEND_FILE).then();
                                            });
                                });
                    });
        });

        return downloadStateService.withLock(chatId, work, busyResponse);
    }

    private Integer extractMessageId(String jsonResponse) {
        if (jsonResponse == null || jsonResponse.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(jsonResponse);
            JsonNode msgIdNode = root.path("result").path("message_id");
            return msgIdNode.isInt() ? msgIdNode.asInt() : null;
        } catch (Exception e) {
            log.warn("Failed to parse message_id from Telegram response", e);
            return null;
        }
    }
}