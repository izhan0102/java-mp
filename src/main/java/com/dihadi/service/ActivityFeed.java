package com.dihadi.service;

import com.dihadi.model.Activity;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** Live event feed, pushed to browsers over Server-Sent Events. */
@Service
public class ActivityFeed {

    private static final int HISTORY = 60;

    private final Deque<Activity> recent = new ArrayDeque<>();
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final AtomicLong seq = new AtomicLong();

    public void publish(String kind, String icon, String text, String... actors) {
        Activity a = new Activity(seq.incrementAndGet(), kind, icon, text, List.of(actors), Instant.now());
        synchronized (recent) {
            recent.addFirst(a);
            while (recent.size() > HISTORY) recent.removeLast();
        }
        broadcast("activity", a);
    }

    public List<Activity> recent(int limit) {
        synchronized (recent) {
            return new ArrayList<>(recent).subList(0, Math.min(limit, recent.size()));
        }
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("hello").data("connected"));
        } catch (IOException e) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    /** Keeps idle connections open through proxies. */
    @Scheduled(fixedRate = 20000)
    public void heartbeat() {
        broadcast("ping", Instant.now().toString());
    }

    private void broadcast(String name, Object data) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
            } catch (Exception e) {
                emitters.remove(emitter);
            }
        }
    }
}
