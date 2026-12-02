package com.app.bot.dto.telegram;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Set;

@JsonInclude(JsonInclude.Include.NON_NULL)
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
    private static final Set<String> VALID_PARSE_MODES = Set.of("HTML", "Markdown", "MarkdownV2");

    public SendAudioDto {
        if (parse_mode != null) {
            String trimmed = parse_mode.trim();
            parse_mode = VALID_PARSE_MODES.contains(trimmed) ? trimmed : null;
        }
    }

    public SendAudioDto(Long chat_id, String audio, String caption) {
        this(chat_id, audio, caption, null, null, null, null, null);
    }
}