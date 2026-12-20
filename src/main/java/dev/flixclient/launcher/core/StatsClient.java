package dev.flixclient.launcher.core;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class StatsClient {
    private static final Pattern SESSION_ID = Pattern.compile("\"sessionId\"\\s*:\\s*\"([0-9a-fA-F-]{36})\"");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private StatsClient() {}

    public static Session start(LauncherConfig config, Consumer<String> log) {
        if (!config.isTelemetryEnabled()) {
            return null;
        }

        URI endpoint;
        try {
            endpoint = URI.create(config.getTelemetryEndpoint().endsWith("/")
                    ? config.getTelemetryEndpoint() : config.getTelemetryEndpoint() + "/");
        } catch (IllegalArgumentException ex) {
            log.accept("[Flix][STATS] Invalid stats endpoint; telemetry was not started.");
            return null;
        }
        String scheme = endpoint.getScheme();
        boolean localHttp = "http".equalsIgnoreCase(scheme)
                && ("localhost".equalsIgnoreCase(endpoint.getHost())
                || "127.0.0.1".equals(endpoint.getHost()));
        if (endpoint.getHost() == null || endpoint.getUserInfo() != null
                || endpoint.getQuery() != null || endpoint.getFragment() != null
                || !("https".equalsIgnoreCase(scheme) || localHttp)) {
            log.accept("[Flix][STATS] Use a valid HTTPS stats endpoint (HTTP is allowed only for localhost).");
            return null;
        }

        Session session = new Session(endpoint, config.getGameVersion(), log);
        session.begin();
        return session;
    }

    public static final class Session implements AutoCloseable {
        private final URI endpoint;
        private final String gameVersion;
        private final Consumer<String> log;
        private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "flix-stats-heartbeat");
            thread.setDaemon(true);
            return thread;
        });
        private final AtomicBoolean closed = new AtomicBoolean();
        private volatile String sessionId;

        private Session(URI endpoint, String gameVersion, Consumer<String> log) {
            this.endpoint = endpoint;
            this.gameVersion = gameVersion;
            this.log = log;
        }

        private void begin() {
            Thread startup = new Thread(() -> {
                try {
                    String response = request("session/start", "{\"gameVersion\":\"" + gameVersion + "\"}");
                    Matcher matcher = SESSION_ID.matcher(response);
                    if (!matcher.find()) {
                        throw new IOException("Stats API returned an invalid session response.");
                    }
                    sessionId = matcher.group(1);
                    if (closed.get()) {
                        sendEnd();
                    } else {
                        heartbeat.scheduleAtFixedRate(this::sendHeartbeat, 60, 60, TimeUnit.SECONDS);
                        log.accept("[Flix][STATS] Anonymous aggregate stats are active.");
                    }
                } catch (Exception ex) {
                    log.accept("[Flix][STATS] Could not reach the opted-in stats server: " + ex.getMessage());
                }
            }, "flix-stats-start");
            startup.setDaemon(true);
            startup.start();
        }

        private void sendHeartbeat() {
            if (closed.get() || sessionId == null) {
                return;
            }
            try {
                request("session/heartbeat", "{\"sessionId\":\"" + sessionId + "\"}");
            } catch (Exception ex) {
                log.accept("[Flix][STATS] Heartbeat failed: " + ex.getMessage());
            }
        }

        private void sendEnd() {
            if (sessionId == null) {
                return;
            }
            try {
                request("session/end", "{\"sessionId\":\"" + sessionId + "\"}");
            } catch (Exception ex) {
                log.accept("[Flix][STATS] Could not close anonymous stats session: " + ex.getMessage());
            }
        }

        private String request(String path, String json) throws Exception {
            HttpRequest request = HttpRequest.newBuilder(endpoint.resolve("api/" + path))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "FlixClientLauncher/3.1")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("Stats API returned HTTP " + response.statusCode() + ".");
            }
            return response.body();
        }

        @Override
        public void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            heartbeat.shutdownNow();
            Thread stop = new Thread(this::sendEnd, "flix-stats-stop");
            stop.setDaemon(true);
            stop.start();
        }
    }
}
