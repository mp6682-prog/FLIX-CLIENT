package dev.flixclient.launcher.ui;

import dev.flixclient.launcher.core.GameLaunchService;
import dev.flixclient.launcher.core.LauncherConfig;
import dev.flixclient.launcher.core.ModrinthModInstaller;
import dev.flixclient.launcher.model.AccountType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.imageio.ImageIO;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Flix's original dark launcher UI with a compact navigation rail,
 * gradient play card, and integrated mod management.
 */
public final class FlixLauncherFrame extends JFrame {
    private static final String UI_FONT = "Segoe UI";
    private static final Color BG_APP = new Color(11, 12, 18);
    private static final Color BG_SIDEBAR = new Color(16, 17, 26);
    private static final Color BG_CARD = new Color(22, 24, 36);
    private static final Color BORDER = new Color(46, 49, 72);
    private static final Color ACCENT_DARK = new Color(102, 51, 224);
    private static final Color ACCENT_LIGHT = new Color(188, 138, 255);
    private static final Color TEXT_MAIN = new Color(242, 244, 255);
    private static final Color TEXT_MUTED = new Color(150, 156, 184);

    private final LauncherConfig config;
    private final GameLaunchService launchService = new GameLaunchService();
    private final ModrinthModInstaller modInstaller = new ModrinthModInstaller();

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentCards = new JPanel(cardLayout);
    private final JTextArea consoleArea = new JTextArea();
    private final DefaultListModel<String> modsModel = new DefaultListModel<>();

    private JButton activeNavBtn;
    private Process runningProcess;
    private JButton playBtn;
    private JButton stopBtn;
    private Runnable syncSettings;

    public FlixLauncherFrame(LauncherConfig config) {
        this.config = config;
        setTitle("Flix Client");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1080, 680);
        setMinimumSize(new Dimension(920, 580));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG_APP);

        root.add(buildSidebar(), BorderLayout.WEST);

        JPanel rightSide = new JPanel(new BorderLayout());
        rightSide.setBackground(BG_APP);
        rightSide.add(buildTopBar(), BorderLayout.NORTH);

        contentCards.setBackground(BG_APP);
        contentCards.add(buildHomePage(), "HOME");
        contentCards.add(buildModsPage(), "MODS");
        contentCards.add(buildCosmeticsPage(), "COSMETICS");
        contentCards.add(buildServersPage(), "SERVERS");
        contentCards.add(buildSettingsPage(), "SETTINGS");
        contentCards.add(buildConsolePage(), "CONSOLE");

        rightSide.add(contentCards, BorderLayout.CENTER);
        root.add(rightSide, BorderLayout.CENTER);

        setContentPane(root);
        refreshModsList();
    }

    private JPanel buildSidebar() {
        JPanel side = new JPanel();
        side.setBackground(BG_SIDEBAR);
        side.setPreferredSize(new Dimension(205, 0));
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, BORDER));

        JLabel logo = new JLabel("FLIX CLIENT");
        logo.setFont(new Font(UI_FONT, Font.BOLD, 20));
        logo.setForeground(ACCENT_LIGHT);
        logo.setBorder(BorderFactory.createEmptyBorder(22, 20, 4, 20));

        JLabel tag = new JLabel("FABRIC CLIENT PREVIEW");
        tag.setFont(new Font(UI_FONT, Font.BOLD, 9));
        tag.setForeground(TEXT_MUTED);
        tag.setBorder(BorderFactory.createEmptyBorder(0, 20, 18, 20));

        side.add(logo);
        side.add(tag);

        side.add(navButton("Home", "HOME", true));
        side.add(navButton("Mods", "MODS", false));
        side.add(navButton("Cosmetics", "COSMETICS", false));
        side.add(navButton("Servers", "SERVERS", false));
        side.add(navButton("Settings", "SETTINGS", false));
        side.add(navButton("Console", "CONSOLE", false));

        side.add(Box.createVerticalGlue());

        JButton storeBtn = new JButton("Open Flix Store");
        storeBtn.setMaximumSize(new Dimension(170, 38));
        storeBtn.setAlignmentX(JComponent.CENTER_ALIGNMENT);
        styleAccentButton(storeBtn, ACCENT_DARK, Color.WHITE);
        storeBtn.addActionListener(e -> openStore());
        side.add(storeBtn);
        side.add(Box.createVerticalStrut(18));

        return side;
    }

    private JButton navButton(String label, String pageKey, boolean selected) {
        JButton btn = new JButton(label);
        btn.setHorizontalAlignment(JButton.LEFT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        btn.setFont(new Font(UI_FONT, Font.BOLD, 13));
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createEmptyBorder(0, 22, 0, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (selected) {
            btn.setBackground(new Color(42, 34, 72));
            btn.setForeground(Color.WHITE);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0, ACCENT_LIGHT),
                    BorderFactory.createEmptyBorder(0, 19, 0, 12)
            ));
            activeNavBtn = btn;
        } else {
            btn.setBackground(BG_SIDEBAR);
            btn.setForeground(TEXT_MUTED);
        }
        btn.addActionListener(e -> {
            if (activeNavBtn != null) {
                activeNavBtn.setBackground(BG_SIDEBAR);
                activeNavBtn.setForeground(TEXT_MUTED);
                activeNavBtn.setBorder(BorderFactory.createEmptyBorder(0, 22, 0, 12));
            }
            btn.setBackground(new Color(42, 34, 72));
            btn.setForeground(Color.WHITE);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0, ACCENT_LIGHT),
                    BorderFactory.createEmptyBorder(0, 19, 0, 12)
            ));
            activeNavBtn = btn;
            cardLayout.show(contentCards, pageKey);
        });
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (btn != activeNavBtn) btn.setBackground(new Color(28, 30, 45));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (btn != activeNavBtn) btn.setBackground(BG_SIDEBAR);
            }
        });
        return btn;
    }

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(BG_APP);
        top.setBorder(BorderFactory.createEmptyBorder(14, 22, 10, 22));

        JPanel profile = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        profile.setOpaque(false);
        JLabel statusDot = new JLabel("●");
        statusDot.setForeground(ACCENT_LIGHT);
        statusDot.setFont(new Font(UI_FONT, Font.BOLD, 10));
        JLabel status = new JLabel(config.getUsername() + "  ·  " + config.getAccountType().label());
        status.setForeground(TEXT_MAIN);
        status.setFont(new Font(UI_FONT, Font.BOLD, 12));
        JLabel preview = new JLabel("PREVIEW");
        preview.setForeground(ACCENT_LIGHT);
        preview.setFont(new Font(UI_FONT, Font.BOLD, 9));
        preview.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(83, 65, 130), 1, true),
                BorderFactory.createEmptyBorder(3, 7, 3, 7)
        ));
        profile.add(statusDot);
        profile.add(status);
        profile.add(preview);

        JPanel badge = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        badge.setOpaque(false);
        JLabel verBadge = new JLabel("MC " + config.getGameVersion() + "  |  " + (config.getRamMb() / 1024) + " GB RAM");
        verBadge.setForeground(ACCENT_LIGHT);
        verBadge.setFont(new Font(UI_FONT, Font.BOLD, 12));
        badge.add(verBadge);

        top.add(profile, BorderLayout.WEST);
        top.add(badge, BorderLayout.EAST);
        return top;
    }

    private JPanel buildHomePage() {
        JPanel page = new JPanel(new BorderLayout(16, 16));
        page.setBackground(BG_APP);
        page.setBorder(BorderFactory.createEmptyBorder(8, 22, 22, 22));

        // Branded launch card.
        JPanel hero = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(58, 28, 130), getWidth(), getHeight(), new Color(18, 20, 34)));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
                g2.dispose();
            }
        };
        hero.setOpaque(false);
        hero.setPreferredSize(new Dimension(0, 230));
        hero.setBorder(BorderFactory.createEmptyBorder(30, 30, 30, 30));

        JPanel heroText = new JPanel();
        heroText.setOpaque(false);
        heroText.setLayout(new BoxLayout(heroText, BoxLayout.Y_AXIS));

        JLabel hTitle = new JLabel("YOUR GAME, YOUR WAY");
        hTitle.setFont(new Font(UI_FONT, Font.BOLD, 34));
        hTitle.setForeground(Color.WHITE);

        JLabel hSub = new JLabel("Sodium performance • Live FPS HUD • Press F8 to toggle the HUD");
        hSub.setFont(new Font(UI_FONT, Font.PLAIN, 14));
        hSub.setForeground(new Color(225, 220, 250));

        heroText.add(hTitle);
        heroText.add(Box.createVerticalStrut(6));
        heroText.add(hSub);
        heroText.add(Box.createVerticalStrut(22));

        JPanel launchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        launchRow.setOpaque(false);

        playBtn = new JButton("LAUNCH " + config.getGameVersion());
        playBtn.setFont(new Font(UI_FONT, Font.BOLD, 16));
        styleAccentButton(playBtn, ACCENT_DARK, Color.WHITE);
        playBtn.setPreferredSize(new Dimension(210, 50));

        stopBtn = new JButton("STOP");
        stopBtn.setEnabled(false);
        styleAccentButton(stopBtn, new Color(55, 58, 82), Color.WHITE);
        stopBtn.setPreferredSize(new Dimension(95, 50));

        playBtn.addActionListener(e -> triggerLaunch());
        stopBtn.addActionListener(e -> {
            if (runningProcess != null && runningProcess.isAlive()) {
                runningProcess.destroyForcibly();
                appendLog("[Flix] Process stopped.");
            }
        });

        launchRow.add(playBtn);
        launchRow.add(stopBtn);
        heroText.add(launchRow);
        hero.add(heroText, BorderLayout.CENTER);

        // Quick info cards
        JPanel cards = new JPanel(new GridLayout(1, 3, 14, 0));
        cards.setOpaque(false);
        cards.add(infoCard("Performance", "Fabric API installs for the HUD; enable Sodium in settings for optimization."));
        cards.add(infoCard("FPS HUD", "The live FPS counter appears at the top-right. Press F8 to show or hide it."));
        cards.add(infoCard("Offline Preview", "Microsoft sign-in is unavailable. Offline mode is for single-player and servers that allow it."));

        page.add(hero, BorderLayout.NORTH);
        page.add(cards, BorderLayout.CENTER);
        return page;
    }

    private JPanel buildModsPage() {
        JPanel page = new JPanel(new BorderLayout(12, 12));
        page.setBackground(BG_APP);
        page.setBorder(BorderFactory.createEmptyBorder(8, 22, 22, 22));

        JLabel header = new JLabel("Installed Mods (.flixclient/instances/default/mods)");
        header.setFont(new Font(UI_FONT, Font.BOLD, 16));
        header.setForeground(TEXT_MAIN);

        JList<String> list = new JList<>(modsModel);
        list.setBackground(BG_CARD);
        list.setForeground(TEXT_MAIN);
        list.setFont(new Font("Monospaced", Font.PLAIN, 13));
        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);

        JButton addBtn = new JButton("Add Mod JAR");
        styleAccentButton(addBtn, ACCENT_DARK, Color.WHITE);
        addBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                try {
                    Path src = chooser.getSelectedFile().toPath();
                    Path dst = launchService.getModsDir(config).resolve(src.getFileName());
                    Files.createDirectories(dst.getParent());
                    Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
                    refreshModsList();
                    appendLog("[Flix] Added mod: " + src.getFileName());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "Failed to add mod: " + ex.getMessage());
                }
            }
        });

        JButton browseBtn = new JButton("Browse Modrinth");
        styleAccentButton(browseBtn, new Color(51, 42, 87), Color.WHITE);
        browseBtn.addActionListener(e -> browseModrinth());

        JButton refreshBtn = new JButton("Refresh");
        styleAccentButton(refreshBtn, BG_CARD, TEXT_MAIN);
        refreshBtn.addActionListener(e -> refreshModsList());

        JButton removeBtn = new JButton("Remove Selected");
        styleAccentButton(removeBtn, new Color(110, 38, 52), Color.WHITE);
        removeBtn.addActionListener(e -> {
            String sel = list.getSelectedValue();
            if (sel != null) {
                try {
                    Files.deleteIfExists(launchService.getModsDir(config).resolve(sel));
                    refreshModsList();
                } catch (Exception ignored) {}
            }
        });

        actions.add(browseBtn);
        actions.add(addBtn);
        actions.add(refreshBtn);
        actions.add(removeBtn);

        page.add(header, BorderLayout.NORTH);
        page.add(scroll, BorderLayout.CENTER);
        page.add(actions, BorderLayout.SOUTH);
        return page;
    }

    private JPanel buildCosmeticsPage() {
        JPanel page = new JPanel(new GridLayout(2, 2, 14, 14));
        page.setBackground(BG_APP);
        page.setBorder(BorderFactory.createEmptyBorder(8, 22, 22, 22));
        page.add(infoCard("Cosmetics preview", "Custom capes are not implemented in this preview."));
        page.add(infoCard("Nametag badge", "Custom overhead logos are not implemented yet."));
        page.add(infoCard("Client menu", "An in-game ClickGUI is not included in this build."));
        page.add(buildLocalSkinCard());
        return page;
    }

    private JPanel buildLocalSkinCard() {
        JPanel card = infoCard("Local character skin",
                "Choose a 64x64 PNG. It changes your own offline-client appearance only; other players will not see it.");
        JLabel selectedSkin = new JLabel(localSkinDescription());
        selectedSkin.setForeground(TEXT_MUTED);
        selectedSkin.setFont(new Font(UI_FONT, Font.PLAIN, 11));

        JButton chooseSkin = new JButton("Choose PNG");
        styleAccentButton(chooseSkin, ACCENT_DARK, Color.WHITE);
        chooseSkin.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Choose a 64x64 Minecraft skin PNG");
            chooser.setFileFilter(new FileNameExtensionFilter("PNG images", "png"));
            if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            Path source = chooser.getSelectedFile().toPath();
            try {
                java.awt.image.BufferedImage image = ImageIO.read(source.toFile());
                if (image == null || image.getWidth() != 64 || image.getHeight() != 64) {
                    throw new IllegalArgumentException("Select a valid 64x64 PNG skin.");
                }
                Path destination = config.getConfigDir().resolve("custom-skin.png");
                Files.createDirectories(destination.getParent());
                Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
                selectedSkin.setText(localSkinDescription());
                appendLog("[Flix] Local skin saved. Restart the game to apply it.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid skin", JOptionPane.ERROR_MESSAGE);
            }
        });

        JButton clearSkin = new JButton("Reset");
        styleAccentButton(clearSkin, BG_CARD, TEXT_MAIN);
        clearSkin.addActionListener(e -> {
            try {
                Files.deleteIfExists(config.getConfigDir().resolve("custom-skin.png"));
                selectedSkin.setText(localSkinDescription());
                appendLog("[Flix] Local skin reset. Restart the game to apply it.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Could not reset skin", JOptionPane.ERROR_MESSAGE);
            }
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.add(chooseSkin);
        actions.add(clearSkin);
        card.add(Box.createVerticalStrut(8));
        card.add(selectedSkin);
        card.add(Box.createVerticalStrut(10));
        card.add(actions);
        return card;
    }

    private String localSkinDescription() {
        return Files.isRegularFile(config.getConfigDir().resolve("custom-skin.png"))
                ? "Custom skin selected"
                : "No local skin selected";
    }

    private JPanel buildServersPage() {
        JPanel page = new JPanel(new BorderLayout(12, 12));
        page.setBackground(BG_APP);
        page.setBorder(BorderFactory.createEmptyBorder(8, 22, 22, 22));

        JLabel title = new JLabel("Quick-Join Servers");
        title.setFont(new Font(UI_FONT, Font.BOLD, 16));
        title.setForeground(TEXT_MAIN);

        JPanel list = new JPanel(new GridLayout(3, 1, 10, 10));
        list.setOpaque(false);
        list.add(infoCard("Flix Network (Featured)", "play.flixclient.dev  •  Duels, SkyWars, BedWars"));
        list.add(infoCard("Hypixel", "mc.hypixel.net  •  Microsoft account required"));
        list.add(infoCard("Local / Offline Test Server", "localhost:25565  •  Offline mode supported"));

        page.add(title, BorderLayout.NORTH);
        page.add(list, BorderLayout.CENTER);
        return page;
    }

    private JPanel buildSettingsPage() {
        JPanel card = new JPanel();
        card.setBackground(BG_CARD);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                BorderFactory.createEmptyBorder(20, 22, 20, 22)
        ));

        JTextField usernameField = new JTextField(config.getUsername());
        styleField(usernameField);

        JComboBox<AccountType> accountCombo = new JComboBox<>(AccountType.values());
        accountCombo.setSelectedItem(config.getAccountType());
        styleCombo(accountCombo);
        JLabel accountHelp = fieldLabel(
                "Premium sign-in needs your Microsoft app ID; Local works offline only.");

        JComboBox<String> versionCombo = new JComboBox<>(GameLaunchService.SUPPORTED_VERSIONS);
        versionCombo.setSelectedItem(config.getGameVersion());
        styleCombo(versionCombo);

        JLabel ramLabel = new JLabel("Allocated RAM: " + config.getRamMb() + " MB (" + String.format("%.1f", config.getRamMb() / 1024.0) + " GB)");
        ramLabel.setForeground(TEXT_MAIN);
        JSlider ramSlider = new JSlider(1024, 16384, config.getRamMb());
        ramSlider.setMajorTickSpacing(4096);
        ramSlider.setMinorTickSpacing(1024);
        ramSlider.setSnapToTicks(true);
        ramSlider.setBackground(BG_CARD);
        ramSlider.setForeground(TEXT_MUTED);
        ramSlider.addChangeListener(e -> {
            int mb = ramSlider.getValue();
            ramLabel.setText("Allocated RAM: " + mb + " MB (" + String.format("%.1f", mb / 1024.0) + " GB)");
        });

        JTextField modJarField = new JTextField(config.getModJarPath());
        styleField(modJarField);
        JButton browseBtn = new JButton("Browse JAR");
        browseBtn.addActionListener(e -> {
            JFileChooser ch = new JFileChooser();
            if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                modJarField.setText(ch.getSelectedFile().getAbsolutePath());
            }
        });
        JPanel jarRow = new JPanel(new BorderLayout(8, 0));
        jarRow.setOpaque(false);
        jarRow.add(modJarField, BorderLayout.CENTER);
        jarRow.add(browseBtn, BorderLayout.EAST);

        JCheckBox fpsCheck = new JCheckBox("Install Sodium FPS optimization mod",
                config.isAutoInstallFpsPack());
        fpsCheck.setBackground(BG_CARD);
        fpsCheck.setForeground(TEXT_MAIN);
        JCheckBox statsCheck = new JCheckBox("Share anonymous aggregate game-version stats (off by default)",
                config.isTelemetryEnabled());
        statsCheck.setBackground(BG_CARD);
        statsCheck.setForeground(TEXT_MAIN);
        JTextField statsEndpointField = new JTextField(config.getTelemetryEndpoint());
        styleField(statsEndpointField);

        syncSettings = () -> {
            config.setUsername(usernameField.getText().trim().isEmpty() ? "Player" : usernameField.getText().trim());
            config.setAccountType((AccountType) accountCombo.getSelectedItem());
            Object ver = versionCombo.getEditor().getItem();
            config.setGameVersion(ver == null ? "1.21.4" : ver.toString().trim());
            config.setRamMb(ramSlider.getValue());
            config.setModJarPath(modJarField.getText().trim());
            config.setAutoInstallFpsPack(fpsCheck.isSelected());
            config.setTelemetryEnabled(statsCheck.isSelected());
            config.setTelemetryEndpoint(statsEndpointField.getText());
            config.save();
            if (playBtn != null) playBtn.setText("LAUNCH " + config.getGameVersion());
        };

        JButton saveBtn = new JButton("Save Settings");
        styleAccentButton(saveBtn, ACCENT_DARK, Color.WHITE);
        saveBtn.addActionListener(e -> {
            syncSettings.run();
            appendLog("[Flix] Settings saved.");
            JOptionPane.showMessageDialog(this, "Settings saved!");
        });

        card.add(fieldLabel("Username")); card.add(usernameField); card.add(Box.createVerticalStrut(10));
        card.add(fieldLabel("Account Type")); card.add(accountCombo); card.add(accountHelp);
        card.add(Box.createVerticalStrut(10));
        card.add(fieldLabel("Minecraft Version")); card.add(versionCombo); card.add(Box.createVerticalStrut(10));
        card.add(ramLabel); card.add(ramSlider); card.add(Box.createVerticalStrut(10));
        card.add(fieldLabel("FlixClient Mod JAR Path")); card.add(jarRow); card.add(Box.createVerticalStrut(12));
        card.add(fpsCheck); card.add(Box.createVerticalStrut(14));
        card.add(statsCheck);
        card.add(fieldLabel("Self-hosted stats API URL (HTTPS)"));
        card.add(statsEndpointField);
        card.add(fieldLabel("Only Minecraft version and temporary session presence are sent; no name or server data."));
        card.add(Box.createVerticalStrut(14));
        card.add(saveBtn);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(BG_APP);
        wrapper.setBorder(BorderFactory.createEmptyBorder(8, 22, 22, 22));
        JScrollPane settingsScroll = new JScrollPane(card);
        settingsScroll.setBorder(null);
        settingsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        settingsScroll.getViewport().setBackground(BG_APP);
        wrapper.add(settingsScroll, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildConsolePage() {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(BG_APP);
        page.setBorder(BorderFactory.createEmptyBorder(8, 22, 22, 22));

        consoleArea.setEditable(false);
        consoleArea.setBackground(new Color(9, 10, 16));
        consoleArea.setForeground(new Color(196, 206, 255));
        consoleArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        consoleArea.setText("[Flix] Flix Client preview ready. Fabric API installs before launch.\n");

        JScrollPane scroll = new JScrollPane(consoleArea);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        page.add(scroll, BorderLayout.CENTER);
        return page;
    }

    private void triggerLaunch() {
        if (syncSettings != null) syncSettings.run();
        playBtn.setEnabled(false);
        stopBtn.setEnabled(true);
        new Thread(() -> {
            try {
                runningProcess = launchService.launch(
                        config,
                        this::appendLog,
                        () -> SwingUtilities.invokeLater(() -> {
                            playBtn.setEnabled(true);
                            stopBtn.setEnabled(false);
                        })
                );
            } catch (Exception ex) {
                appendLog("[Flix][ERROR] " + ex.getMessage());
                SwingUtilities.invokeLater(() -> {
                    playBtn.setEnabled(true);
                    stopBtn.setEnabled(false);
                });
            }
        }, "flix-launch-worker").start();
    }

    private void refreshModsList() {
        modsModel.clear();
        for (String name : launchService.listInstalledMods(config)) {
            modsModel.addElement(name);
        }
    }

    private void browseModrinth() {
            String query = JOptionPane.showInputDialog(this,
                    "Search Modrinth for Fabric mods compatible with Minecraft " + config.getGameVersion() + ":",
                    "Browse Modrinth", JOptionPane.PLAIN_MESSAGE);
            if (query == null || query.isBlank()) {
                return;
            }

            appendLog("[Flix] Searching Modrinth for: " + query.trim());
            new SwingWorker<java.util.List<ModrinthModInstaller.ModSearchResult>, Void>() {
                @Override
                protected java.util.List<ModrinthModInstaller.ModSearchResult> doInBackground() throws Exception {
                    return modInstaller.searchMods(query.trim(), config.getGameVersion());
                }

                @Override
                protected void done() {
                    try {
                        var results = get();
                        if (results.isEmpty()) {
                            JOptionPane.showMessageDialog(FlixLauncherFrame.this,
                                    "No compatible Fabric mods were found.", "Modrinth", JOptionPane.INFORMATION_MESSAGE);
                            return;
                        }
                        Object selected = JOptionPane.showInputDialog(FlixLauncherFrame.this,
                                "Choose a mod to install:", "Modrinth Results", JOptionPane.PLAIN_MESSAGE,
                                null, results.toArray(), results.get(0));
                        if (selected instanceof ModrinthModInstaller.ModSearchResult mod) {
                            installModrinth(mod);
                        }
                    } catch (Exception ex) {
                        showModrinthError(ex);
                    }
                }
            }.execute();
        }

    private void installModrinth(ModrinthModInstaller.ModSearchResult mod) {
            appendLog("[Flix] Installing " + mod.title() + "...");
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    modInstaller.installMod(mod.slug(), config.getGameVersion(),
                            launchService.getModsDir(config), FlixLauncherFrame.this::appendLog);
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();
                        refreshModsList();
                        JOptionPane.showMessageDialog(FlixLauncherFrame.this,
                                mod.title() + " is installed. Restart Minecraft if it is already running.",
                                "Mod installed", JOptionPane.INFORMATION_MESSAGE);
                    } catch (Exception ex) {
                        showModrinthError(ex);
                    }
                }
            }.execute();
        }

    private void showModrinthError(Exception ex) {
        Throwable cause = ex.getCause() == null ? ex : ex.getCause();
        appendLog("[Flix][ERROR] Modrinth: " + cause.getMessage());
        JOptionPane.showMessageDialog(this, "Modrinth request failed: " + cause.getMessage(),
                "Modrinth error", JOptionPane.ERROR_MESSAGE);
    }

    private void appendLog(String line) {
        SwingUtilities.invokeLater(() -> {
            consoleArea.append(line + "\n");
            consoleArea.setCaretPosition(consoleArea.getDocument().getLength());
        });
    }

    private void openStore() {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(config.getStoreUrl()));
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Store URL: " + config.getStoreUrl());
        }
    }

    private JPanel infoCard(String title, String body) {
        JPanel p = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(31, 33, 51), getWidth(), getHeight(), BG_CARD));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g2.setColor(BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel t = new JLabel(title);
        t.setFont(new Font(UI_FONT, Font.BOLD, 15));
        t.setForeground(ACCENT_LIGHT);
        JLabel b = new JLabel("<html><body style='width:220px'>" + body + "</body></html>");
        b.setFont(new Font(UI_FONT, Font.PLAIN, 12));
        b.setForeground(TEXT_MUTED);
        p.add(t);
        p.add(Box.createVerticalStrut(8));
        p.add(b);
        return p;
    }

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(TEXT_MUTED);
        l.setFont(new Font(UI_FONT, Font.BOLD, 12));
        l.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        return l;
    }

    private void styleField(JTextField f) {
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        f.setBackground(new Color(32, 35, 52));
        f.setForeground(TEXT_MAIN);
        f.setCaretColor(TEXT_MAIN);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));
    }

    private void styleCombo(JComboBox<?> c) {
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        c.setBackground(new Color(32, 35, 52));
        c.setForeground(TEXT_MAIN);
    }

    private void styleAccentButton(JButton b, Color bg, Color fg) {
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        b.setUI(new BasicButtonUI() {
            @Override
            public void paint(Graphics g, JComponent component) {
                JButton button = (JButton) component;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = button.getBackground();
                if (!button.isEnabled()) {
                    fill = new Color(48, 49, 61);
                } else if (button.getModel().isPressed()) {
                    fill = fill.darker();
                } else if (button.getModel().isRollover()) {
                    fill = fill.brighter();
                }
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, button.getWidth(), button.getHeight(), 14, 14);
                g2.setColor(new Color(255, 255, 255, 24));
                g2.drawRoundRect(0, 0, button.getWidth() - 1, button.getHeight() - 1, 14, 14);
                g2.dispose();
                super.paint(g, component);
            }
        });
        b.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (b.isEnabled()) b.setBackground(bg.brighter());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                b.setBackground(bg);
            }
        });
    }
}
