package dev.flixclient.launcher;

import dev.flixclient.launcher.core.LauncherConfig;
import dev.flixclient.launcher.ui.FlixLauncherFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class LauncherApp {
    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> {
            LauncherConfig config = LauncherConfig.load();
            new FlixLauncherFrame(config).setVisible(true);
        });
    }
}
