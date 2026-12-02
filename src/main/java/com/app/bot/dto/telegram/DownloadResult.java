package com.app.bot.dto.telegram;

import java.nio.file.Path;

public record DownloadResult(
        boolean success,
        Path audioFile,
        Path thumbnailFile,
        Path tempDir,
        String musicName,
        String singerName,
        Integer duration,
        String errorMessage
) {
    public static DownloadResult ok(
            Path audioFile,
            Path thumbnailFile,
            Path tempDir,
            String musicName,
            String singerName,
            Integer duration
    ) {
        return new DownloadResult(true, audioFile, thumbnailFile, tempDir, musicName, singerName, duration, null);
    }

    public static DownloadResult fail(String msg, Path tempDir) {
        return new DownloadResult(false, null, null, tempDir, null, null, null, msg);
    }
}