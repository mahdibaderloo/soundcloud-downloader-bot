package com.app.bot.dto.telegram;

public record InlineKeyboardButton(
        String text,
        String callback_data,
        String url
) {}

