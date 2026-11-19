package com.app.bot.dto.telegram;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramUpdateDto(
        Long update_id,
        TelegramMessageDto message
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramMessageDto(
            TelegramChatDto chat,
            String text
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TelegramChatDto(
            Long id
    ) {}
}