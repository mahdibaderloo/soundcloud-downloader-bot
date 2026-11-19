package com.app.bot.dto.telegram;

public record SendAudioDto(
        Long chat_id,
        String audio,
        String caption,
        String parse_mode,
        String performer,
        String title,
        Integer duration,
        InlineKeyboardMarkup reply_markup
) {
    public SendAudioDto(Long chat_id, String audio, String caption) {
        this(chat_id, audio, caption, null, null, null, null, null);
    }
}