package com.app.bot.client;

import com.app.bot.dto.telegram.KeyboardButton;
import com.app.bot.dto.telegram.ReplyKeyboardMarkup;
import com.app.bot.dto.telegram.SendAudioDto;
import com.app.bot.dto.telegram.SendMessageDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
public class TelegramClient {

    private final WebClient webClient;

    public TelegramClient(WebClient.Builder webClientBuilder, @Value("${telegram.bot.token}") String token) {
        this.webClient = webClientBuilder
                .baseUrl("https://api.telegram.org/bot" + token)
                .build();
    }

    public Mono<String> sendMessage(Long chatId, String text) {
        return webClient.post()
                .uri("/sendMessage")
                .bodyValue(new SendMessageDto(chatId, text))
                .retrieve()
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
                .bodyToMono(String.class);
    }

    public Mono<String> sendAudio(Long chatId, String audioUrl, String caption) {
        return webClient.post()
                .uri("/sendAudio")
                .bodyValue(new SendAudioDto(chatId, audioUrl, caption))
                .retrieve()
                .bodyToMono(String.class);
    }
}