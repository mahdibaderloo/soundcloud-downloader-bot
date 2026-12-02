package com.app.bot.constant;

public class BotMessages {

    public static final String HELLO_MESSAGE = "";
    public static final String START = "👋 Welcome! Please choose an option below";
    public static final String HELP = "❤️ Tap Download or send a SoundCloud track link directly";
    public static final String DOWNLOAD = "🔗 Please send a SoundCloud link";
    public static final String INVALID_LINK = "⚠️ Please send a valid SoundCloud link";
    public static final String PLEASE_WAIT = "❌ A file is currently being downloaded. Please wait until the download and submission of the song are complete.";
    public static final String PLEASE_SEND_LINK = "👀 Select the desired option or send a SoundCloud link";
    public static final String DOWNLOADING_TRACK = "⏳ Analyzing and downloading the track from SoundCloud...";
    public static final String DOWNLOAD_SUCCESS = "✅ Track downloaded and sent successfully!";
    public static final String CAN_NOT_DOWNLOAD = "❌ This track cannot be downloaded.";
    public static final String ERROR_SEND_FILE = "❌ Sending the audio file on Telegram failed";
    public static final String DRM_PROTECTED = "⚠️ This track is protected by DRM and cannot be downloaded";

    public static final String AUDIO_CAPTION_TEMPLATE = """
            🎧 %s
            🎤 %s
            ⏱ %s

            ☁️ @soundcloudly_bot
            """;

    public static String formatAudioCaption(String musicName, String singerName, Integer durationSeconds) {
        String safeMusic = (musicName == null || musicName.isBlank()) ? "Unknown Track" : musicName.trim();
        String safeSinger = (singerName == null || singerName.isBlank()) ? "Unknown Artist" : singerName.trim();
        String formattedDuration = formatDuration(durationSeconds);
        return AUDIO_CAPTION_TEMPLATE.formatted(safeMusic, safeSinger, formattedDuration).strip();
    }

    private static String formatDuration(Integer seconds) {
        if (seconds == null || seconds <= 0) {
            return "Unknown";
        }
        int totalSeconds = seconds;
        int hours = totalSeconds / 3600;
        int minutes = (totalSeconds % 3600) / 60;
        int secs = totalSeconds % 60;

        if (hours > 0) {
            return String.format("%d:%02d:%02d", hours, minutes, secs);
        }
        return String.format("%02d:%02d", minutes, secs);
    }

}
