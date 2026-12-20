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
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        java.awt.Font defaultFont = new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12);
        for (String key : new String[]{"Button.font", "Label.font", "ComboBox.font",
                "TextField.font", "TextArea.font", "List.font", "CheckBox.font"}) {
            UIManager.put(key, defaultFont);
        }
        SwingUtilities.invokeLater(() -> {
            LauncherConfig config = LauncherConfig.load();
            new FlixLauncherFrame(config).setVisible(true);
        });
    }
}
