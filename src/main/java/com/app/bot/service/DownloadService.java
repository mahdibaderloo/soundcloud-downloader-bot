package com.app.bot.service;

import com.app.bot.dto.telegram.DownloadResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class DownloadService {

    private static final Logger log = LoggerFactory.getLogger(DownloadService.class);
    private static final Set<String> IMAGE_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp");

    private final SoundCloudService soundCloudService;

    public DownloadService(SoundCloudService soundCloudService) {
        this.soundCloudService = soundCloudService;
    }

    private record TrackMeta(String title, String uploader, Integer duration) {}

    public Mono<DownloadResult> downloadAudioToTempAsync(String soundCloudUrl) {
        return Mono.fromCallable(() -> downloadAudioToTemp(soundCloudUrl))
                .subscribeOn(Schedulers.boundedElastic());
    }

    public DownloadResult downloadAudioToTemp(String soundCloudUrl) {
        Path tempDir = null;
        try {
            tempDir = Files.createTempDirectory("sc-download-" + UUID.randomUUID());
            TrackMeta meta = fetchTrackMeta(soundCloudUrl);

            Path outputTemplate = tempDir.resolve("%(title)s.%(ext)s");
            List<String> command = soundCloudService.buildBaseCommand();
            command.add("--write-thumbnail");
            command.add("--convert-thumbnails");
            command.add("jpg");
            command.add("-o");
            command.add(outputTemplate.toString());
            command.add(soundCloudUrl);

            ProcessBuilder processBuilder = new ProcessBuilder(command);
            processBuilder.redirectErrorStream(true);
            Process process = processBuilder.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append(System.lineSeparator());
                }
            }

            boolean finished = process.waitFor(120, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                cleanupTempDir(tempDir);
                log.warn("yt-dlp download timed out after 120s for url={}", soundCloudUrl);
                return DownloadResult.fail("Download timed out after 120 seconds.", null);
            }

            List<Path> filesInDir;
            try (var stream = Files.list(tempDir)) {
                filesInDir = stream.filter(Files::isRegularFile).toList();
            }

            Path thumbnailFile = filesInDir.stream()
                    .filter(this::isImageFile)
                    .findFirst()
                    .orElse(null);

            Path audioFile = filesInDir.stream()
                    .filter(path -> !isImageFile(path))
                    .findFirst()
                    .orElse(null);

            int exitCode = process.exitValue();
            String processOutput = output.toString();

            if (exitCode != 0) {
                if (processOutput.contains("DRM protected")) {
                    cleanupTempDir(tempDir);
                    log.warn("Track is DRM protected for url={}", soundCloudUrl);
                    return DownloadResult.fail("This track is DRM protected and cannot be downloaded.", null);
                }

                if (audioFile == null || !Files.exists(audioFile)) {
                    cleanupTempDir(tempDir);
                    log.error("yt-dlp download failed (exitCode={}) for url={}: {}", exitCode, soundCloudUrl, processOutput);
                    return DownloadResult.fail("Failed to download audio track.", null);
                }

                log.warn("yt-dlp exited with code {} for url={}, but audio file exists; continuing.", exitCode, soundCloudUrl);
            }

            if (audioFile == null || !Files.exists(audioFile)) {
                cleanupTempDir(tempDir);
                log.error("Downloaded audio file not found in tempDir={} for url={}", tempDir, soundCloudUrl);
                return DownloadResult.fail("Downloaded audio file was not found.", null);
            }

            String rawFileName = audioFile.getFileName().toString();
            String baseName = rawFileName.contains(".")
                    ? rawFileName.substring(0, rawFileName.lastIndexOf('.'))
                    : rawFileName;

            String musicName = (meta.title() != null && !meta.title().isBlank()) ? meta.title().trim() : baseName;
            String singerName = (meta.uploader() != null && !meta.uploader().isBlank()) ? meta.uploader().trim() : null;

            if (singerName == null && musicName.contains(" - ")) {
                String[] parts = musicName.split(" - ", 2);
                singerName = parts[0].trim();
                musicName = parts[1].trim();
            }
            if (singerName == null || singerName.isBlank()) {
                singerName = "Unknown Artist";
            }

            log.info("Successfully downloaded audio='{}', thumbnail='{}', singer='{}', duration={}s for url={}",
                    audioFile.getFileName(),
                    thumbnailFile != null ? thumbnailFile.getFileName() : "none",
                    singerName,
                    meta.duration(),
                    soundCloudUrl);

            return DownloadResult.ok(audioFile, thumbnailFile, tempDir, musicName, singerName, meta.duration());

        } catch (Exception e) {
            log.error("Unexpected error while downloading audio for url={}", soundCloudUrl, e);
            if (tempDir != null) {
                cleanupTempDir(tempDir);
            }
            return DownloadResult.fail("Unexpected error occurred during audio download.", null);
        }
    }

    private TrackMeta fetchTrackMeta(String soundCloudUrl) {
        try {
            List<String> cmd = soundCloudService.buildBaseCommand();
            cmd.add("--skip-download");
            cmd.add("--print");
            cmd.add("%(title)s\t%(uploader)s\t%(duration)s");
            cmd.add(soundCloudUrl);

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(false);
            Process process = pb.start();

            String firstLine = null;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                firstLine = reader.readLine();
            }

            boolean finished = process.waitFor(30, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new TrackMeta(null, null, null);
            }

            if (process.exitValue() == 0 && firstLine != null && !firstLine.isBlank()) {
                String[] parts = firstLine.split("\t", -1);
                String title = parts.length > 0 && !"NA".equalsIgnoreCase(parts[0].trim()) ? parts[0].trim() : null;
                String uploader = parts.length > 1 && !"NA".equalsIgnoreCase(parts[1].trim()) ? parts[1].trim() : null;
                Integer duration = null;
                if (parts.length > 2 && !"NA".equalsIgnoreCase(parts[2].trim())) {
                    try {
                        duration = (int) Math.round(Double.parseDouble(parts[2].trim()));
                    } catch (NumberFormatException ignored) {
                    }
                }
                return new TrackMeta(title, uploader, duration);
            }
        } catch (Exception e) {
            log.warn("Failed fetching metadata via yt-dlp for url={}", soundCloudUrl, e);
        }
        return new TrackMeta(null, null, null);
    }

    private boolean isImageFile(Path path) {
        String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return IMAGE_EXTENSIONS.stream().anyMatch(fileName::endsWith);
    }

    public void cleanupTempDir(Path tempDir) {
        if (tempDir == null || !Files.exists(tempDir)) {
            return;
        }
        try (var walk = Files.walk(tempDir)) {
            walk.sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (Exception ex) {
                            log.warn("Failed to delete temp path {}", path, ex);
                        }
                    });
        } catch (Exception e) {
            log.warn("Failed to clean up temp directory {}", tempDir, e);
        }
    }
}