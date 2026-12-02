package com.app.bot.dto.telegram;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramUpdateDto(
        Long update_id,
        TelegramMessageDto message,
        TelegramCallbackQueryDto callback_query
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramMessageDto(
            Long message_id,
            TelegramChatDto chat,
            String text
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramChatDto(
            Long id
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramCallbackQueryDto(
            String id,
            TelegramMessageDto message,
            String data
    ) {}
}