package com.app.bot.dto;

public record InlineKeyboardButton(
        String text,
        String callback_data,
        String url
) {}

