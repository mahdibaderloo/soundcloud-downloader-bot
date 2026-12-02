//package com.app.bot.polling;
//
//import com.app.bot.service.BotMessageService;
//import com.fasterxml.jackson.databind.JsonNode;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.context.annotation.Profile;
//import org.springframework.scheduling.annotation.Scheduled;
//import org.springframework.stereotype.Component;
//import org.springframework.web.reactive.function.client.WebClient;
//import reactor.core.publisher.Mono;
//
//@Component
//@Profile("polling")
//@Slf4j
//public class TelegramPollingRunner {
//
//    private final WebClient telegramWebClient;
//    private final BotMessageService botMessageService;
//    private final ObjectMapper objectMapper = new ObjectMapper();
//    private long offset = 0;
//
//    public TelegramPollingRunner(
//            WebClient.Builder webClientBuilder,
//            @Value("${telegram.bot.token}") String botToken,
//            BotMessageService botMessageService) {
//        this.telegramWebClient = webClientBuilder
//                .baseUrl("https://api.telegram.org/bot" + botToken)
//                .build();
//        this.botMessageService = botMessageService;
//    }
//
//    @Scheduled(fixedDelay = 2000)
//    public void pollUpdates() {
//        telegramWebClient.get()
//                .uri(uriBuilder -> uriBuilder
//                        .path("/getUpdates")
//                        .queryParam("offset", offset)
//                        .queryParam("timeout", 3)
//                        .build())
//                .retrieve()
//                .bodyToMono(String.class)
//                .onErrorResume(ex -> {
//                    System.err.println("Polling error: " + ex.getMessage());
//                    return Mono.empty();
//                })
//                .blockOptional()
//                .ifPresent(this::processResponse);
//    }
//
//    private void processResponse(String body) {
//        log.info(body);
//        try {
//            JsonNode root = objectMapper.readTree(body);
//            if (!root.path("ok").asBoolean(false)) {
//                return;
//            }
//            for (JsonNode update : root.path("result")) {
//                long updateId = update.path("update_id").asLong();
//                if (updateId >= offset) {
//                    offset = updateId + 1;
//                }
//                JsonNode message = update.path("message");
//                if (message.has("text") && message.has("chat")) {
//                    long chatId = message.path("chat").path("id").asLong();
//                    String text = message.path("text").asText();
//                    botMessageService.handleTextMessage(chatId, text)
//                            .doOnError(err -> System.err.println("Error handling message: " + err.getMessage()))
//                            .onErrorResume(err -> Mono.empty())
//                            .block();
//                }
//            }
//        } catch (Exception ex) {
//            System.err.println("JSON parse error: " + ex.getMessage());
//        }
//    }
//}