package dev.flixclient.launcher.core;

import dev.flixclient.launcher.model.AccountType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class LauncherConfig {
    private static final Path CONFIG_DIR = Path.of(System.getProperty("user.home"), ".flixclient");
    private static final Path CONFIG_FILE = CONFIG_DIR.resolve("launcher.properties");

    private String username = "Player";
    private AccountType accountType = AccountType.OFFLINE;
    private String gameVersion = "1.21.4";
    private String fabricLoaderVersion = "0.16.10";
    private int ramMb = 8192; // Up to 16384 MB (16 GB)
    private String javaPath = detectDefaultJava();
    private String gameDir = CONFIG_DIR.resolve("instances/default").toString();
    private String modJarPath = CONFIG_DIR.resolve("mods/flixclient-0.1.0-dev.jar").toString();
    private boolean autoInstallFpsPack = true;
    private boolean enableRightShiftMenu = true;
    private boolean enableOverheadLogo = true;
    private boolean telemetryEnabled;
    private String telemetryEndpoint = "";
    private String storeUrl = "https://flixclient.dev/store";

    public static LauncherConfig load() {
        LauncherConfig cfg = new LauncherConfig();
        if (!Files.exists(CONFIG_FILE)) return cfg;
        Properties p = new Properties();
        try (var in = Files.newInputStream(CONFIG_FILE)) {
            p.load(in);
            cfg.username = p.getProperty("username", cfg.username);
            cfg.accountType = AccountType.valueOf(p.getProperty("accountType", cfg.accountType.name()));
            cfg.gameVersion = p.getProperty("gameVersion", cfg.gameVersion);
            cfg.fabricLoaderVersion = p.getProperty("fabricLoaderVersion", cfg.fabricLoaderVersion);
            cfg.ramMb = clampRam(Integer.parseInt(p.getProperty("ramMb", String.valueOf(cfg.ramMb))));
            cfg.javaPath = p.getProperty("javaPath", cfg.javaPath);
            cfg.gameDir = p.getProperty("gameDir", cfg.gameDir);
            cfg.modJarPath = p.getProperty("modJarPath", cfg.modJarPath);
            cfg.autoInstallFpsPack = Boolean.parseBoolean(p.getProperty("autoInstallFpsPack", "true"));
            cfg.enableRightShiftMenu = Boolean.parseBoolean(p.getProperty("enableRightShiftMenu", "true"));
            cfg.enableOverheadLogo = Boolean.parseBoolean(p.getProperty("enableOverheadLogo", "true"));
            cfg.telemetryEnabled = Boolean.parseBoolean(p.getProperty("telemetryEnabled", "false"));
            cfg.telemetryEndpoint = p.getProperty("telemetryEndpoint", "");
            cfg.storeUrl = p.getProperty("storeUrl", cfg.storeUrl);
        } catch (Exception ignored) {}
        return cfg;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Properties p = new Properties();
            p.setProperty("username", username);
            p.setProperty("accountType", accountType.name());
            p.setProperty("gameVersion", gameVersion);
            p.setProperty("fabricLoaderVersion", fabricLoaderVersion);
            p.setProperty("ramMb", String.valueOf(clampRam(ramMb)));
            p.setProperty("javaPath", javaPath);
            p.setProperty("gameDir", gameDir);
            p.setProperty("modJarPath", modJarPath);
            p.setProperty("autoInstallFpsPack", String.valueOf(autoInstallFpsPack));
            p.setProperty("enableRightShiftMenu", String.valueOf(enableRightShiftMenu));
            p.setProperty("enableOverheadLogo", String.valueOf(enableOverheadLogo));
            p.setProperty("telemetryEnabled", String.valueOf(telemetryEnabled));
            p.setProperty("telemetryEndpoint", telemetryEndpoint);
            p.setProperty("storeUrl", storeUrl);
            try (var out = Files.newOutputStream(CONFIG_FILE)) {
                p.store(out, "Flix Client Launcher Configuration");
            }
            Files.writeString(CONFIG_DIR.resolve("flixclient-profile.json"), toJson(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {}
    }

    private String toJson() {
        return "{\n" +
                "  \"client\": \"Flix Client\",\n" +
                "  \"username\": \"" + escape(username) + "\",\n" +
                "  \"accountType\": \"" + accountType.name() + "\",\n" +
                "  \"version\": \"" + escape(gameVersion) + "\",\n" +
                "  \"fabricLoader\": \"" + escape(fabricLoaderVersion) + "\",\n" +
                "  \"ramMb\": " + clampRam(ramMb) + "\n" +
                "}\n";
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static int clampRam(int mb) {
        return Math.max(1024, Math.min(16384, mb));
    }

    private static String detectDefaultJava() {
        Path javaBin = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java");
        return javaBin.toString();
    }

    public Path getConfigDir() { return CONFIG_DIR; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public AccountType getAccountType() { return accountType; }
    public void setAccountType(AccountType accountType) { this.accountType = accountType; }
    public String getGameVersion() { return gameVersion; }
    public void setGameVersion(String gameVersion) { this.gameVersion = gameVersion; }
    public String getFabricLoaderVersion() { return fabricLoaderVersion; }
    public void setFabricLoaderVersion(String v) { this.fabricLoaderVersion = v; }
    public int getRamMb() { return ramMb; }
    public void setRamMb(int ramMb) { this.ramMb = clampRam(ramMb); }
    public String getJavaPath() { return javaPath; }
    public void setJavaPath(String javaPath) { this.javaPath = javaPath; }
    public String getGameDir() { return gameDir; }
    public void setGameDir(String gameDir) { this.gameDir = gameDir; }
    public String getModJarPath() { return modJarPath; }
    public void setModJarPath(String modJarPath) { this.modJarPath = modJarPath; }
    public boolean isAutoInstallFpsPack() { return autoInstallFpsPack; }
    public void setAutoInstallFpsPack(boolean autoInstallFpsPack) { this.autoInstallFpsPack = autoInstallFpsPack; }
    public boolean isEnableRightShiftMenu() { return enableRightShiftMenu; }
    public void setEnableRightShiftMenu(boolean enableRightShiftMenu) { this.enableRightShiftMenu = enableRightShiftMenu; }
    public boolean isEnableOverheadLogo() { return enableOverheadLogo; }
    public void setEnableOverheadLogo(boolean enableOverheadLogo) { this.enableOverheadLogo = enableOverheadLogo; }
    public boolean isTelemetryEnabled() { return telemetryEnabled; }
    public void setTelemetryEnabled(boolean enabled) { this.telemetryEnabled = enabled; }
    public String getTelemetryEndpoint() { return telemetryEndpoint; }
    public void setTelemetryEndpoint(String endpoint) {
        this.telemetryEndpoint = endpoint == null ? "" : endpoint.trim();
    }
    public String getStoreUrl() { return storeUrl; }
    public void setStoreUrl(String storeUrl) { this.storeUrl = storeUrl; }
}
