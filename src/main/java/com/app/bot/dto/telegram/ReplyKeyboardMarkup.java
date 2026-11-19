package com.app.bot.dto.telegram;

import java.util.List;

public record ReplyKeyboardMarkup(
        List<List<KeyboardButton>> keyboard,
        Boolean resize_keyboard,
        Boolean one_time_keyboard
) {
    public ReplyKeyboardMarkup(List<List<KeyboardButton>> keyboard) {
        this(keyboard, true, false);
    }
}
