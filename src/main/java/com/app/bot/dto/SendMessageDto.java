package com.app.bot.dto;

import java.util.List;

public record SendMessageDto(
        Long chat_id,
        String text,
        String parse_mode,
        InlineKeyboardMarkup reply_markup
) {
    public SendMessageDto(Long chat_id, String text) {
        this(chat_id, text, null, null);
    }
}