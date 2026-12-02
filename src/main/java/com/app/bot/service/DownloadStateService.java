package com.app.bot.service;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.concurrent.ConcurrentHashMap;

@Service
public class DownloadStateService {

    private final ConcurrentHashMap<Long, Boolean> activeDownloads = new ConcurrentHashMap<>();

    public boolean tryAcquire(Long chatId) {
        return activeDownloads.putIfAbsent(chatId, Boolean.TRUE) == null;
    }

    public boolean isDownloading(Long chatId) {
        return Boolean.TRUE.equals(activeDownloads.get(chatId));
    }

    public void release(Long chatId) {
        activeDownloads.remove(chatId);
    }

    public <T> Mono<T> withLock(Long chatId, Mono<T> action, Mono<T> busyFallback) {
        if (!tryAcquire(chatId)) {
            return busyFallback;
        }
        return action.doFinally(signal -> release(chatId));
    }
}