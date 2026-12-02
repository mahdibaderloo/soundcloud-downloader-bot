package com.app.bot.client;

import com.app.bot.dto.telegram.KeyboardButton;
import com.app.bot.dto.telegram.ReplyKeyboardMarkup;
import com.app.bot.dto.telegram.SendAudioDto;
import com.app.bot.dto.telegram.SendMessageDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Component
public class TelegramClient {

    private static final Logger log = LoggerFactory.getLogger(TelegramClient.class);

    private final WebClient webClient;

    public TelegramClient(WebClient.Builder webClientBuilder, @Value("${telegram.bot.token}") String token) {
        this.webClient = webClientBuilder
                .baseUrl("https://api.telegram.org/bot" + token)
                .build();
    }

    private Mono<? extends Throwable> handleTelegramError(ClientResponse response, String method, Long chatId) {
        return response.bodyToMono(String.class)
                .defaultIfEmpty("(empty error body)")
                .flatMap(errorBody -> {
                    log.error("Telegram API error on {} for chatId={} (status={}): {}",
                            method, chatId, response.statusCode(), errorBody);
                    return Mono.error(new RuntimeException("Telegram API error: " + errorBody));
                });
    }

    public Mono<String> sendMessage(Long chatId, String text) {
        return webClient.post()
                .uri("/sendMessage")
                .bodyValue(new SendMessageDto(chatId, text))
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> handleTelegramError(res, "sendMessage", chatId))
                .bodyToMono(String.class);
    }

    public Mono<String> sendMainMenu(Long chatId, String text) {
        var btnDownload = new KeyboardButton("Download");
        var btnHelp = new KeyboardButton("Help");
        var keyboard = new ReplyKeyboardMarkup(List.of(List.of(btnDownload, btnHelp)));

        return webClient.post()
                .uri("/sendMessage")
                .bodyValue(new SendMessageDto(chatId, text, keyboard))
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> handleTelegramError(res, "sendMessage(menu)", chatId))
                .bodyToMono(String.class);
    }

    public Mono<String> sendAudio(Long chatId, String audioUrl, String caption) {
        return webClient.post()
                .uri("/sendAudio")
                .bodyValue(new SendAudioDto(chatId, audioUrl, caption))
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> handleTelegramError(res, "sendAudio(url)", chatId))
                .bodyToMono(String.class);
    }

    public Mono<String> sendAudioFile(
            Long chatId,
            Path audioFilePath,
            Path thumbnailFilePath,
            String caption,
            String title,
            String performer,
            Integer duration) {

        MultipartBodyBuilder bodyBuilder = new MultipartBodyBuilder();
        bodyBuilder.part("chat_id", String.valueOf(chatId));

        String audioFilename = audioFilePath.getFileName() != null
                ? audioFilePath.getFileName().toString()
                : "audio.m4a";

        try {
            InputStreamResource audioResource = new InputStreamResource(Files.newInputStream(audioFilePath)) {
                @Override
                public String getFilename() {
                    return audioFilename;
                }

                @Override
                public long contentLength() throws IOException {
                    return Files.size(audioFilePath);
                }
            };

            bodyBuilder.part("audio", audioResource)
                    .header("Content-Disposition", "form-data; name=\"audio\"; filename=\"" + audioFilename + "\"");

            if (thumbnailFilePath != null && Files.exists(thumbnailFilePath)) {
                String thumbFilename = thumbnailFilePath.getFileName() != null
                        ? thumbnailFilePath.getFileName().toString()
                        : "thumb.jpg";

                InputStreamResource thumbResource = new InputStreamResource(Files.newInputStream(thumbnailFilePath)) {
                    @Override
                    public String getFilename() {
                        return thumbFilename;
                    }

                    @Override
                    public long contentLength() throws IOException {
                        return Files.size(thumbnailFilePath);
                    }
                };

                bodyBuilder.part("thumbnail", thumbResource, MediaType.IMAGE_JPEG)
                        .header("Content-Disposition", "form-data; name=\"thumbnail\"; filename=\"" + thumbFilename + "\"");
            }
        } catch (IOException e) {
            return Mono.error(new RuntimeException("Failed to open audio or thumbnail file", e));
        }

        if (caption != null && !caption.isBlank()) {
            bodyBuilder.part("caption", caption);
        }
        if (title != null && !title.isBlank()) {
            bodyBuilder.part("title", title);
        }
        if (performer != null && !performer.isBlank()) {
            bodyBuilder.part("performer", performer);
        }
        if (duration != null && duration > 0) {
            bodyBuilder.part("duration", String.valueOf(duration));
        }

        return webClient.post()
                .uri("/sendAudio")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(bodyBuilder.build()))
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> handleTelegramError(res, "sendAudio(file+thumb)", chatId))
                .bodyToMono(String.class);
    }

    public Mono<String> editMessageText(Long chatId, Integer messageId, String text) {
        if (messageId == null) {
            return Mono.empty();
        }
        Map<String, Object> body = Map.of(
                "chat_id", chatId,
                "message_id", messageId,
                "text", text
        );

        return webClient.post()
                .uri("/editMessageText")
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> handleTelegramError(res, "editMessageText", chatId))
                .bodyToMono(String.class);
    }

    public Mono<String> clearInlineKeyboard(Long chatId, Integer messageId) {
        Map<String, Object> body = Map.of(
                "chat_id", chatId,
                "message_id", messageId,
                "reply_markup", Map.of("inline_keyboard", List.of())
        );

        return webClient.post()
                .uri("/editMessageReplyMarkup")
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> handleTelegramError(res, "editMessageReplyMarkup", chatId))
                .bodyToMono(String.class);
    }

}