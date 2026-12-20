package dev.flixclient.launcher.core;

import java.io.InputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Downloads Mojang version manifests, client JAR, libraries, natives, assets,
 * and Fabric Loader profile JSON + Maven libraries so Flix Client can actually boot.
 */
public final class MojangFabricDownloader {
    private static final String VERSION_MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String FABRIC_META_BASE = "https://meta.fabricmc.net/v2/versions/loader/";
    private static final String MAVEN_BASE = "https://maven.fabricmc.net/";
    private static final String ASSET_BASE = "https://resources.download.minecraft.net/";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public record PreparedClasspath(List<String> classpathEntries, Path nativesDir, Path assetsDir,
                                    String assetIndexId) {}

    public PreparedClasspath prepareGame(LauncherConfig config, Consumer<String> log) throws Exception {
        Path root = config.getConfigDir();
        Path versionsDir = root.resolve("versions").resolve(config.getGameVersion());
        Path libsDir = root.resolve("libraries");
        Path nativesDir = Path.of(config.getGameDir()).resolve("natives");
        Path assetsDir = root.resolve("assets");
        Files.createDirectories(versionsDir);
        Files.createDirectories(libsDir);
        Files.createDirectories(nativesDir);
        Files.createDirectories(assetsDir);

        String mcVersion = config.getGameVersion();
        String loaderVer = config.getFabricLoaderVersion();

        log.accept("[Flix][DL] Fetching Mojang version manifest...");
        String manifestJson = getText(VERSION_MANIFEST_URL);
        String versionUrl = extractVersionUrl(manifestJson, mcVersion);
        if (versionUrl == null) {
            throw new IllegalStateException("Minecraft version not found in Mojang manifest: " + mcVersion);
        }

        Path versionJsonFile = versionsDir.resolve(mcVersion + ".json");
        String versionJson = getText(versionUrl);
        Files.writeString(versionJsonFile, versionJson, StandardCharsets.UTF_8);

        // 1. Download client JAR
        String clientJarUrl = extractJsonString(versionJson, "\"client\"\\s*:\\s*\\{[^}]*\"url\"\\s*:\\s*\"([^\"]+)\"");
        Path clientJar = versionsDir.resolve(mcVersion + "-client.jar");
        if (clientJarUrl != null && !Files.exists(clientJar)) {
            log.accept("[Flix][DL] Downloading Minecraft " + mcVersion + " client JAR...");
            downloadFile(clientJarUrl, clientJar);
        }

        // 2. Download the asset index and its referenced files, including sounds.
        String assetIndexUrl = extractJsonString(versionJson, "\"assetIndex\"\\s*:\\s*\\{[^}]*\"url\"\\s*:\\s*\"([^\"]+)\"");
        String assetIndexId = extractJsonString(versionJson, "\"assetIndex\"\\s*:\\s*\\{[^}]*\"id\"\\s*:\\s*\"([^\"]+)\"");
        if (assetIndexUrl == null || assetIndexId == null) {
            throw new IllegalStateException("Minecraft asset index is missing for version " + mcVersion + ".");
        }
        Path indexFile = assetsDir.resolve("indexes").resolve(assetIndexId + ".json");
        if (!Files.exists(indexFile)) {
            log.accept("[Flix][DL] Downloading asset index " + assetIndexId + "...");
            Files.createDirectories(indexFile.getParent());
            Files.writeString(indexFile, getText(assetIndexUrl), StandardCharsets.UTF_8);
        }
        downloadAssets(Files.readString(indexFile, StandardCharsets.UTF_8), assetsDir, log);

        Set<String> classpath = new LinkedHashSet<>();
        if (Files.exists(clientJar)) {
            classpath.add(clientJar.toString());
        }

        // 3. Download Mojang libraries + extract natives
        Matcher libMatcher = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+\\.jar)\"").matcher(versionJson);
        int libCount = 0;
        while (libMatcher.find() && libCount < 120) {
            String url = libMatcher.group(1);
            if (!url.contains("libraries.minecraft.net")) continue;
            String fileName = url.substring(url.lastIndexOf('/') + 1);
            Path target = libsDir.resolve("mojang").resolve(fileName);
            if (!Files.exists(target)) {
                try {
                    downloadFile(url, target);
                } catch (Exception ignored) {
                    continue;
                }
            }
            classpath.add(target.toString());
            if (fileName.contains("natives")) {
                extractNatives(target, nativesDir);
            }
            libCount++;
        }
        log.accept("[Flix][DL] Verified " + libCount + " Mojang library JARs.");

        // 4. Fetch Fabric Loader profile JSON & download Fabric libraries
        String fabricProfileUrl = FABRIC_META_BASE + mcVersion + "/" + loaderVer + "/profile/json";
        log.accept("[Flix][DL] Fetching Fabric Loader " + loaderVer + " profile...");
        String fabricJson = getText(fabricProfileUrl);
        Files.writeString(versionsDir.resolve("fabric-" + mcVersion + "-" + loaderVer + ".json"), fabricJson, StandardCharsets.UTF_8);

        Matcher nameMatcher = Pattern.compile("\"name\"\\s*:\\s*\"([^:]+):([^:]+):([^\"]+)\"").matcher(fabricJson);
        Matcher urlMatcher = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"").matcher(fabricJson);
        List<String> bases = new ArrayList<>();
        while (urlMatcher.find()) {
            String u = urlMatcher.group(1);
            if (u.startsWith("https://")) bases.add(u.endsWith("/") ? u : u + "/");
        }
        if (bases.isEmpty()) bases.add(MAVEN_BASE);

        while (nameMatcher.find()) {
            String group = nameMatcher.group(1).replace('.', '/');
            String artifact = nameMatcher.group(2);
            String ver = nameMatcher.group(3);
            String relPath = group + "/" + artifact + "/" + ver + "/" + artifact + "-" + ver + ".jar";
            Path jarPath = libsDir.resolve("fabric").resolve(relPath);
            if (!Files.exists(jarPath)) {
                for (String base : bases) {
                    try {
                        downloadFile(base + relPath, jarPath);
                        break;
                    } catch (Exception ignored) {}
                }
            }
            if (Files.exists(jarPath)) {
                classpath.add(jarPath.toString());
            }
        }

        // 5. Include FlixClient mod JAR on classpath reference / mods sync
        Path modJar = Path.of(config.getModJarPath());
        if (Files.exists(modJar)) {
            Path synced = Path.of(config.getGameDir()).resolve("mods").resolve(modJar.getFileName());
            Files.createDirectories(synced.getParent());
            Files.copy(modJar, synced, StandardCopyOption.REPLACE_EXISTING);
        }

        return new PreparedClasspath(new ArrayList<>(classpath), nativesDir, assetsDir, assetIndexId);
    }

    private void downloadAssets(String assetIndexJson, Path assetsDir, Consumer<String> log) throws Exception {
        Matcher matcher = Pattern.compile("\"hash\"\\s*:\\s*\"([a-f0-9]{40})\"\\s*,\\s*\"size\"\\s*:\\s*(\\d+)")
                .matcher(assetIndexJson);
        Map<String, Long> assets = new LinkedHashMap<>();
        while (matcher.find()) {
            assets.put(matcher.group(1), Long.parseLong(matcher.group(2)));
        }
        if (assets.isEmpty()) {
            throw new IllegalStateException("Minecraft asset index contains no downloadable assets.");
        }
        List<Map.Entry<String, Long>> missingAssets = new ArrayList<>();
        for (Map.Entry<String, Long> asset : assets.entrySet()) {
            String hash = asset.getKey();
            Path target = assetsDir.resolve("objects").resolve(hash.substring(0, 2)).resolve(hash);
            if (!Files.isRegularFile(target) || Files.size(target) != asset.getValue()) {
                missingAssets.add(asset);
            }
        }
        int missingCount = missingAssets.size();
        if (missingCount > 0) {
            log.accept("[Flix][DL] Downloading " + missingCount + " missing Minecraft assets (including audio)...");
        }

        ExecutorService executor = Executors.newFixedThreadPool(8);
        List<Future<?>> downloads = new ArrayList<>();
        AtomicInteger completed = new AtomicInteger();
        try {
            for (Map.Entry<String, Long> asset : missingAssets) {
                String hash = asset.getKey();
                long expectedSize = asset.getValue();
                Path target = assetsDir.resolve("objects").resolve(hash.substring(0, 2)).resolve(hash);
                downloads.add(executor.submit(() -> {
                    Path temporary = target.resolveSibling(target.getFileName() + ".part");
                    try {
                        downloadFile(ASSET_BASE + hash.substring(0, 2) + "/" + hash, temporary);
                        if (Files.size(temporary) != expectedSize) {
                            throw new IOException("Downloaded Minecraft asset has an unexpected size: " + hash);
                        }
                        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                        int count = completed.incrementAndGet();
                        if (count % 100 == 0) {
                            log.accept("[Flix][DL] Downloaded " + count + " of " + missingCount
                                    + " missing assets...");
                        }
                    } catch (Exception ex) {
                        throw new java.util.concurrent.CompletionException(ex);
                    } finally {
                        try {
                            Files.deleteIfExists(temporary);
                        } catch (IOException ignored) {
                        }
                    }
                }));
            }

            for (Future<?> download : downloads) {
                download.get();
            }
        } catch (java.util.concurrent.ExecutionException ex) {
            for (Future<?> download : downloads) {
                download.cancel(true);
            }
            Throwable cause = ex.getCause();
            throw new IOException("Failed to download Minecraft sound or resource assets.",
                    cause == null ? ex : cause);
        } catch (InterruptedException ex) {
            for (Future<?> download : downloads) {
                download.cancel(true);
            }
            Thread.currentThread().interrupt();
            throw ex;
        } finally {
            executor.shutdownNow();
        }
        log.accept("[Flix][DL] Minecraft assets ready (" + assets.size() + " indexed files).");
    }

    private void extractNatives(Path jar, Path nativesDir) {
        try (InputStream in = Files.newInputStream(jar); ZipInputStream zis = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String n = entry.getName();
                if (n.endsWith(".dll") || n.endsWith(".so") || n.endsWith(".dylib")) {
                    Path out = nativesDir.resolve(Path.of(n).getFileName().toString());
                    if (!Files.exists(out)) {
                        Files.copy(zis, out, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private String getText(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "FlixClientLauncher/3.0")
                .timeout(Duration.ofSeconds(30))
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() >= 400) {
            throw new RuntimeException("HTTP " + resp.statusCode() + " for " + url);
        }
        return resp.body();
    }

    private void downloadFile(String url, Path target) throws Exception {
        Files.createDirectories(target.getParent());
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "FlixClientLauncher/3.0")
                .timeout(Duration.ofSeconds(60))
                .GET().build();
        HttpResponse<Path> resp = http.send(req, HttpResponse.BodyHandlers.ofFile(target));
        if (resp.statusCode() >= 400) {
            Files.deleteIfExists(target);
            throw new RuntimeException("HTTP " + resp.statusCode() + " for " + url);
        }
    }

    private static String extractVersionUrl(String manifestJson, String versionId) {
        Pattern p = Pattern.compile("\\{\\s*\"id\"\\s*:\\s*\"" + Pattern.quote(versionId) + "\"[^}]*\"url\"\\s*:\\s*\"([^\"]+)\"");
        Matcher m = p.matcher(manifestJson);
        return m.find() ? m.group(1) : null;
    }

    private static String extractJsonString(String json, String regex) {
        Matcher m = Pattern.compile(regex).matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
