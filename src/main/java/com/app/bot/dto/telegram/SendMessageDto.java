package com.app.bot.dto.telegram;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SendMessageDto(
        Long chat_id,
        String text,
        String parse_mode,
        Object reply_markup
) {
    public SendMessageDto(Long chat_id, String text) {
        this(chat_id, text, null, null);
    }

    public SendMessageDto(Long chat_id, String text, ReplyKeyboardMarkup replyKeyboard) {
        this(chat_id, text, null, replyKeyboard);
    }

    public SendMessageDto(Long chat_id, String text, InlineKeyboardMarkup inlineKeyboard) {
        this(chat_id, text, null, inlineKeyboard);
    }
}