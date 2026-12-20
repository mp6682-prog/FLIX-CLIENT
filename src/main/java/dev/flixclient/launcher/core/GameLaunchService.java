package dev.flixclient.launcher.core;

import dev.flixclient.launcher.model.AccountType;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public final class GameLaunchService {
    public static final String[] SUPPORTED_VERSIONS = {
        "1.21.4", "1.21.3", "1.21.1", "1.20.6", "1.20.4", "1.19.4", "1.18.2", "1.16.5"
    };

    private final MojangFabricDownloader downloader = new MojangFabricDownloader();
    private final ModrinthModInstaller modInstaller = new ModrinthModInstaller();

    public Path getInstanceDir(LauncherConfig config) {
        return Path.of(config.getGameDir()).resolve("mc-" + config.getGameVersion());
    }

    public Path getModsDir(LauncherConfig config) {
        return getInstanceDir(config).resolve("mods");
    }

    public List<String> listInstalledMods(LauncherConfig config) {
        Path modsDir = getModsDir(config);
        List<String> names = new ArrayList<>();
        try {
            Files.createDirectories(modsDir);
            try (var stream = Files.list(modsDir)) {
                stream.filter(p -> p.toString().endsWith(".jar") || p.toString().endsWith(".jar.disabled"))
                      .sorted()
                      .forEach(p -> names.add(p.getFileName().toString()));
            }
        } catch (Exception ignored) {}
        return names;
    }

    public void prepareInstance(LauncherConfig config, Consumer<String> log) throws Exception {
        Path gameDir = getInstanceDir(config);
        Path modsDir = getModsDir(config);
        Path configDir = gameDir.resolve("config");
        Files.createDirectories(modsDir);
        Files.createDirectories(configDir);

        if ("1.21.4".equals(config.getGameVersion())) {
            Path modJar = Path.of(config.getModJarPath());
            Path bundledMod = Path.of(GameLaunchService.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).resolveSibling("flixclient-0.1.0-dev.jar");
            if (!Files.isRegularFile(modJar) && Files.isRegularFile(bundledMod)) {
                modJar = bundledMod;
            }
            if (Files.isRegularFile(modJar)) {
                Path targetMod = modsDir.resolve(modJar.getFileName());
                Files.copy(modJar, targetMod, StandardCopyOption.REPLACE_EXISTING);
                log.accept("[Flix] Synced Flix HUD and local skin mod.");
            } else {
                log.accept("[Flix] Flix HUD mod JAR not found; continuing without Flix HUD.");
            }
        } else {
            log.accept("[Flix] Flix HUD and local skin features are available on Minecraft 1.21.4 only.");
        }

        modInstaller.installPerformanceMods(config.getGameVersion(), modsDir,
                config.getConfigDir(), config.isAutoInstallFpsPack(), log);
    }

    public Process launch(LauncherConfig config, Consumer<String> log, Runnable onExit) throws Exception {
        if (!List.of(SUPPORTED_VERSIONS).contains(config.getGameVersion())) {
            throw new IllegalArgumentException("Unsupported Minecraft version: " + config.getGameVersion());
        }
        if (config.getAccountType() == AccountType.MICROSOFT) {
            throw new IllegalStateException(
                    "Premium sign-in is not configured. A Microsoft Entra public application ID and OAuth sign-in are required. Choose Local (offline) for single-player or servers that allow offline accounts."
            );
        }

        prepareInstance(config, log);
        config.save();

        MojangFabricDownloader.PreparedClasspath prep = downloader.prepareGame(config, log);

        String offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + config.getUsername()).getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "");
        String accessToken = "0";

        int ram = LauncherConfig.clampRam(config.getRamMb());
        String classpath = String.join(File.pathSeparator, prep.classpathEntries());

        List<String> cmd = new ArrayList<>();
        cmd.add(config.getJavaPath());
        cmd.add("-Xms" + Math.min(ram, 2048) + "M");
        cmd.add("-Xmx" + ram + "M");
        cmd.add("-XX:+UseG1GC");
        cmd.add("-XX:+ParallelRefProcEnabled");
        cmd.add("-XX:MaxGCPauseMillis=30");
        cmd.add("-XX:+UnlockExperimentalVMOptions");
        cmd.add("-XX:+DisableExplicitGC");
        cmd.add("-XX:G1HeapRegionSize=8M");
        cmd.add("-Djava.library.path=" + prep.nativesDir());
        cmd.add("-Dfabric.addMods=" + getModsDir(config));
        cmd.add("-Dflix.client=true");
        cmd.add("-cp");
        cmd.add(classpath);
        cmd.add("net.fabricmc.loader.impl.launch.knot.KnotClient");
        cmd.add("--username"); cmd.add(config.getUsername());
        cmd.add("--version"); cmd.add(config.getGameVersion());
        cmd.add("--gameDir"); cmd.add(getInstanceDir(config).toString());
        cmd.add("--assetsDir"); cmd.add(prep.assetsDir().toString());
        cmd.add("--assetIndex"); cmd.add(prep.assetIndexId());
        cmd.add("--uuid"); cmd.add(offlineUuid);
        cmd.add("--accessToken"); cmd.add(accessToken);
        cmd.add("--userType"); cmd.add("legacy");
        cmd.add("--versionType"); cmd.add("release");

        log.accept("[Flix] Booting Fabric KnotClient (" + config.getGameVersion() + ", " + ram + " MB RAM)...");
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(getInstanceDir(config).toFile());
        pb.redirectErrorStream(true);

        Process process = pb.start();
        StatsClient.Session statsSession = StatsClient.start(config, log);
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) log.accept(line);
            } catch (Exception ignored) {
            } finally {
                if (statsSession != null) {
                    statsSession.close();
                }
                onExit.run();
            }
        }, "flix-game-log");
        reader.setDaemon(true);
        reader.start();
        return process;
    }
}
