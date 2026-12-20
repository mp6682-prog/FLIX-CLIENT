package dev.flixclient.launcher.core;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ModrinthModInstaller {
    private static final String API_BASE = "https://api.modrinth.com/v2/project/";
    private static final Pattern JAR_URL = Pattern.compile(
            "\"url\"\\s*:\\s*\"(https://cdn\\.modrinth\\.com/[^\"\\\\]+\\.jar)\"");
    public record ModSearchResult(String slug, String title, String description) {
        @Override
        public String toString() {
            String summary = description.length() > 90 ? description.substring(0, 87) + "..." : description;
            return title + " — " + summary;
        }
    }

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public void installPerformanceMods(String gameVersion, Path modsDir, Path configDir, boolean installSodium,
                                       Consumer<String> log) throws Exception {
        List<String> managedFiles = new ArrayList<>();
        List<String> projects = new ArrayList<>(List.of("fabric-api"));
        if (installSodium) {
            projects.addAll(List.of("sodium", "lithium", "ferrite-core", "immediatelyfast", "entityculling"));
        }
        for (String project : projects) {
            String installed = installProject(project, gameVersion, modsDir, log, "fabric-api".equals(project));
            if (installed != null) {
                managedFiles.add(installed);
            }
        }

        Files.createDirectories(configDir);
        Path index = configDir.resolve("flix-managed-mods.txt");
        List<String> previousFiles = Files.exists(index) ? Files.readAllLines(index) : List.of();
        for (String previous : previousFiles) {
            if (!managedFiles.contains(previous) && previous.matches("[A-Za-z0-9._+-]+\\.jar")) {
                Files.deleteIfExists(modsDir.resolve(previous));
            }
        }
        Files.write(index, managedFiles);
    }

    public List<ModSearchResult> searchMods(String query, String gameVersion) throws Exception {
        String facets = "[[\"project_type:mod\"],[\"versions:" + gameVersion + "\"],[\"categories:fabric\"]]";
        String url = "https://api.modrinth.com/v2/search?query="
                + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&facets=" + URLEncoder.encode(facets, StandardCharsets.UTF_8)
                + "&limit=20";
        String response = getText(url);
        List<ModSearchResult> results = new ArrayList<>();
        for (String object : topLevelObjects(response)) {
            if (!"mod".equals(extractString(object, "project_type"))) {
                continue;
            }
            String slug = extractString(object, "slug");
            String title = extractString(object, "title");
            if (slug == null || title == null) {
                continue;
            }
            String description = extractString(object, "description");
            results.add(new ModSearchResult(slug, title,
                    description == null ? "No description" : description));
        }
        return results;
    }

    public void installMod(String slug, String gameVersion, Path modsDir, Consumer<String> log) throws Exception {
        if (slug == null || !slug.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid Modrinth project slug.");
        }
        installProject(slug, gameVersion, modsDir, log, true);
    }

    private String installProject(String project, String gameVersion, Path modsDir,
                                  Consumer<String> log, boolean required) throws Exception {
        String encodedVersion = "%5B%22" + gameVersion + "%22%5D";
        String apiUrl = API_BASE + project + "/version?game_versions=" + encodedVersion
                + "&loaders=%5B%22fabric%22%5D";
        String versions = getText(apiUrl);
        Matcher matcher = JAR_URL.matcher(versions);
        if (!matcher.find()) {
            if (!required) {
                log.accept("[Flix] Skipping " + project + ": no compatible Fabric release for Minecraft "
                        + gameVersion + ".");
                return null;
            }
            throw new IOException("No Fabric-compatible " + project + " release is available for Minecraft "
                    + gameVersion + ".");
        }

        URI downloadUri = URI.create(matcher.group(1));
        if (!"cdn.modrinth.com".equals(downloadUri.getHost())) {
            throw new IOException("Unexpected download host for " + project + ".");
        }

        String filename = Path.of(downloadUri.getPath()).getFileName().toString();
        if (!filename.matches("[A-Za-z0-9._+-]+\\.jar")) {
            throw new IOException("Invalid " + project + " filename from Modrinth.");
        }

        Files.createDirectories(modsDir);
        Path destination = modsDir.resolve(filename);
        if (!Files.isRegularFile(destination)) {
            Path temporary = modsDir.resolve(filename + ".part");
            try {
                download(downloadUri, temporary);
                try {
                    Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                    Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
            log.accept("[Flix] Installed " + project + " -> " + filename);
        } else {
            log.accept("[Flix] " + project + " is ready: " + filename);
        }
        return filename;
    }

    private static List<String> topLevelObjects(String json) {
        List<String> objects = new ArrayList<>();
        int hitsKey = json.indexOf("\"hits\"");
        int arrayStart = hitsKey < 0 ? -1 : json.indexOf('[', hitsKey);
        if (arrayStart < 0) {
            return objects;
        }

        boolean inString = false;
        boolean escaped = false;
        int objectDepth = 0;
        int start = -1;
        for (int i = arrayStart + 1; i < json.length(); i++) {
            char current = json.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (current == '\\') {
                    escaped = true;
                } else if (current == '"') {
                    inString = false;
                }
                continue;
            }
            if (current == '"') {
                inString = true;
            } else if (current == '{') {
                if (objectDepth == 0) {
                    start = i;
                }
                objectDepth++;
            } else if (current == '}' && objectDepth > 0) {
                objectDepth--;
                if (objectDepth == 0 && start >= 0) {
                    objects.add(json.substring(start, i + 1));
                    start = -1;
                }
            } else if (current == ']' && objectDepth == 0) {
                break;
            }
        }
        return objects;
    }

    private static String extractString(String json, String key) {
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(key)
                + "\"\\s*:\\s*(?:\"((?:\\\\.|[^\"\\\\])*)\"|(\\d+))");
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            return null;
        }
        String value = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
        return value.replace("\\\"", "\"").replace("\\n", " ").replace("\\r", " ");
    }

    private String getText(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "FlixClientLauncher/3.0")
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IOException("Modrinth returned HTTP " + response.statusCode() + ".");
        }
        return response.body();
    }

    private void download(URI uri, Path target) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("User-Agent", "FlixClientLauncher/3.0")
                .timeout(Duration.ofSeconds(90))
                .GET()
                .build();
        HttpResponse<Path> response = http.send(request, HttpResponse.BodyHandlers.ofFile(target));
        if (response.statusCode() >= 400) {
            Files.deleteIfExists(target);
            throw new IOException("Modrinth download returned HTTP " + response.statusCode() + ".");
        }
        if (Files.size(target) > 100L * 1024 * 1024) {
            Files.deleteIfExists(target);
            throw new IOException("Downloaded mod exceeded the 100 MB size limit.");
        }
    }
}
