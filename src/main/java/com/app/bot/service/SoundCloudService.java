package com.app.bot.service;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Optional;

@Service
public class SoundCloudService {

    public Optional<String> getDirectAudioUrl(String soundCloudUrl) {
        try {
            ProcessBuilder processBuilder = new ProcessBuilder("yt-dlp", "--no-warnings", "-g", soundCloudUrl);
            processBuilder.redirectErrorStream(true);

            Process process = processBuilder.start();

            String firstLine;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                firstLine = reader.readLine();
            }

            int exitCode = process.waitFor();
            if (exitCode == 0 && firstLine != null && firstLine.startsWith("http")) {
                return Optional.of(firstLine.trim());
            }
            return Optional.empty();

        } catch (Exception e) {
            e.printStackTrace();
            return Optional.empty();
        }
    }
}