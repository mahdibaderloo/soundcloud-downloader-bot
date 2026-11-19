package com.app.bot.dto.telegram;

import java.util.List;

public record InlineKeyboardMarkup(
        List<List<InlineKeyboardButton>> inline_keyboard
) {}
