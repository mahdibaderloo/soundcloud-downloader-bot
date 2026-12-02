package com.app.bot.service;

import com.app.bot.constant.BotMessages;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class SoundCloudService {

    private final boolean proxyEnabled;
    private final String proxyHost;
    private final int proxyPort;
    private final String proxyType;

    public SoundCloudService(
            @Value("${telegram.proxy.enabled:false}") boolean proxyEnabled,
            @Value("${telegram.proxy.host:127.0.0.1}") String proxyHost,
            @Value("${telegram.proxy.port:10808}") int proxyPort,
            @Value("${telegram.proxy.type:SOCKS5}") String proxyType) {
        this.proxyEnabled = proxyEnabled;
        this.proxyHost = proxyHost;
        this.proxyPort = proxyPort;
        this.proxyType = proxyType;
    }

    public record ExtractionResult(boolean success, String directUrl, String errorMessage, boolean drmProtected) {
        public static ExtractionResult ok(String url) {
            return new ExtractionResult(true, url, null, false);
        }

        public static ExtractionResult drm() {
            return new ExtractionResult(false, null, BotMessages.DRM_PROTECTED, true);
        }

        public static ExtractionResult fail(String msg) {
            return new ExtractionResult(false, null, msg, false);
        }
    }

    public Mono<ExtractionResult> extractAudioInfoAsync(String soundCloudUrl) {
        return Mono.fromCallable(() -> extractAudioInfo(soundCloudUrl))
                .subscribeOn(Schedulers.boundedElastic());
    }

    public ExtractionResult extractAudioInfo(String soundCloudUrl) {
        try {
            List<String> command = buildBaseCommand();
            command.add("-g");
            command.add(soundCloudUrl);

            ProcessBuilder processBuilder = new ProcessBuilder(command);
            processBuilder.redirectErrorStream(false);
            Process process = processBuilder.start();

            boolean finished = process.waitFor(45, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                log.error("yt-dlp timed out after 45s for url={}", soundCloudUrl);
                return ExtractionResult.fail("⏱️ The time for extracting track data has come to an end");
            }

            String directUrl = readFirstUrl(process);
            String errorOutput = readAllError(process);
            int exitCode = process.exitValue();

            if (exitCode == 0 && directUrl != null) {
                return ExtractionResult.ok(directUrl);
            }

            if (errorOutput.contains("DRM protected")) {
                log.warn("DRM protected track for url={}", soundCloudUrl);
                return ExtractionResult.drm();
            }

            log.error("yt-dlp failed (exitCode={}) for url={}: {}", exitCode, soundCloudUrl, errorOutput);
            return ExtractionResult.fail("⚠ Error extracting the audio link from SoundCloud");

        } catch (Exception e) {
            log.error("Exception running yt-dlp for url={}", soundCloudUrl, e);
            return ExtractionResult.fail("⚠ Internal error while processing the link");
        }
    }

    public Optional<String> getDirectAudioUrl(String soundCloudUrl) {
        ExtractionResult result = extractAudioInfo(soundCloudUrl);
        return result.success() ? Optional.ofNullable(result.directUrl()) : Optional.empty();
    }

    public List<String> buildBaseCommand() {
        List<String> command = new ArrayList<>();
        command.add("yt-dlp");
        command.add("--no-warnings");
        command.add("-f");
        command.add("bestaudio/best");
        command.add("--user-agent");
        command.add("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
        command.add("--add-header");
        command.add("Referer:https://soundcloud.com/");

        if (proxyEnabled) {
            String scheme = "HTTP".equalsIgnoreCase(proxyType) ? "http" : "socks5";
            command.add("--proxy");
            command.add(scheme + "://" + proxyHost + ":" + proxyPort);
        }
        return command;
    }

    private String readFirstUrl(Process process) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    return trimmed;
                }
            }
        } catch (Exception e) {
            log.warn("Failed reading yt-dlp stdout", e);
        }
        return null;
    }

    private String readAllError(Process process) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader errReader = new BufferedReader(new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
            String errLine;
            while ((errLine = errReader.readLine()) != null) {
                sb.append(errLine).append(System.lineSeparator());
            }
        } catch (Exception e) {
            log.warn("Failed reading yt-dlp stderr", e);
        }
        return sb.toString();
    }
}