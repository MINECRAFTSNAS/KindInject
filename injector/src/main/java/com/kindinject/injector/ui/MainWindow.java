package com.kindinject.injector.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.kindinject.common.StageResult;
import com.kindinject.injector.attach.InjectionManager;
import com.kindinject.injector.attach.InjectionStatus;
import com.kindinject.injector.logging.InjectorLogger;
import com.kindinject.injector.process.MinecraftProcess;
import com.kindinject.injector.process.ProcessScanner;
import com.kindinject.injector.process.RuntimeDetector;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.GridBagLayout;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.awt.Graphics;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.List;

/** CLIENT INJECTOR. Scanning and injection stay on worker threads; Swing updates stay on the EDT. */
public final class MainWindow extends JFrame implements InjectionManager.Listener {
    private final InjectorLogger log;
    private final InjectionManager manager;
    private final ProcessScanner scanner;
    private final ProcessPanel processes = new ProcessPanel(this::onSelect);
    private final VersionPanel details = new VersionPanel();
    private final InjectionPanel injection = new InjectionPanel();
    private final LogPanel logs = new LogPanel();
    private final JLabel statusBar = new JLabel("  Ready · Select a Minecraft process");
    private final JLabel statusChip = new JLabel("READY");
    private MinecraftProcess selected;

    public static void launch(InjectorLogger log, File agentJar, String attachProblem) {
        FlatDarkLaf.setup();
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 12);
        UIManager.put("ProgressBar.arc", 8);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.background", Ui.BG);
        UIManager.put("ScrollBar.track", Ui.CARD);
        UIManager.put("ScrollBar.thumb", new Color(0x574486));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("Panel.background", Ui.BG);
        UIManager.put("defaultFont", new Font("Segoe UI", Font.PLAIN, 12));
        UIManager.put("SplitPane.background", Ui.BG);
        UIManager.put("SplitPaneDivider.background", Ui.BG);
        UIManager.put("SplitPaneDivider.border", BorderFactory.createEmptyBorder());
        UIManager.put("Table.background", Ui.CARD);
        UIManager.put("Table.foreground", Ui.TEXT);
        UIManager.put("Table.selectionBackground", new Color(0x39305D));
        UIManager.put("Table.selectionForeground", Ui.TEXT);
        UIManager.put("TableHeader.background", new Color(0x1A1C31));
        UIManager.put("TableHeader.foreground", Ui.DIM);
        UIManager.put("Table.gridColor", new Color(0x292B43));

        SwingUtilities.invokeLater(() -> {
            MainWindow window = new MainWindow(log, agentJar);
            window.setVisible(true);
            log.info("CLIENT INJECTOR started. Agent: " + agentJar.getAbsolutePath()
                    + (agentJar.isFile() ? "" : " (MISSING)"));
            log.info("Injector log file: " + (log.file() == null ? "-" : log.file().getAbsolutePath()));
            if (attachProblem != null) {
                log.error(attachProblem);
                window.injection.inject.setEnabled(false);
                window.setStatus("ATTACH UNAVAILABLE", Ui.ERR);
            } else {
                window.refresh();
            }
        });
    }

    private MainWindow(InjectorLogger log, File agentJar) {
        super("CLIENT INJECTOR");
        this.log = log;
        this.manager = new InjectionManager(log, agentJar);
        this.scanner = new ProcessScanner(log, new RuntimeDetector());
        manager.setListener(this);
        log.addListener(logs);

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Ui.BG);
        root.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));
        root.add(createHeader(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setOpaque(false);

        JPanel targets = new JPanel(new GridBagLayout());
        targets.setOpaque(false);
        GridBagConstraints targetConstraints = new GridBagConstraints();
        targetConstraints.gridy = 0;
        targetConstraints.fill = GridBagConstraints.BOTH;
        targetConstraints.weighty = 1;
        targetConstraints.insets = new Insets(0, 0, 0, 12);
        targetConstraints.gridx = 0;
        targetConstraints.weightx = 0.68;
        targets.add(Ui.section("MINECRAFT PROCESSES", processes), targetConstraints);
        targetConstraints.gridx = 1;
        targetConstraints.weightx = 0.32;
        targetConstraints.insets = new Insets(0, 0, 0, 0);
        targets.add(Ui.section("TARGET DETAILS", details), targetConstraints);
        targets.setPreferredSize(new Dimension(0, 204));
        targets.setMinimumSize(new Dimension(0, 188));
        body.add(targets, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                Ui.section("INJECTION PROGRESS", injection),
                Ui.section("INJECTION LOG", logs));
        split.setResizeWeight(0.49);
        split.setDividerSize(8);
        split.setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics graphics) {
                        Graphics g = graphics.create();
                        g.setColor(Ui.BG);
                        g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(Ui.BORDER);
                        if (getOrientation() == JSplitPane.VERTICAL_SPLIT) {
                            int x = Math.max(0, getWidth() / 2 - 18);
                            g.fillRoundRect(x, Math.max(0, getHeight() / 2 - 1), 36, 2, 2, 2);
                        }
                        g.dispose();
                    }
                };
            }
        });
        split.setBorder(null);
        split.setOpaque(false);
        split.setContinuousLayout(true);
        split.setOneTouchExpandable(false);
        split.setPreferredSize(new Dimension(0, 456));
        split.setDividerLocation(240);
        body.add(split, BorderLayout.CENTER);

        root.add(body, BorderLayout.CENTER);
        statusBar.setForeground(Ui.DIM);
        statusBar.setFont(statusBar.getFont().deriveFont(Font.PLAIN, 11f));
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(6, 0, 0, 0)));
        root.add(statusBar, BorderLayout.SOUTH);
        setContentPane(root);

        processes.refresh.addActionListener(event -> refresh());
        injection.inject.addActionListener(event -> inject());
        injection.inject.setEnabled(false);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                manager.shutdown();
                logs.close();
                log.close();
                System.exit(0);
            }
        });

        setMinimumSize(new Dimension(940, 700));
        setSize(1120, 800);
        setLocationRelativeTo(null);
    }

    private JPanel createHeader() {
        Ui.SurfacePanel header = Ui.surface(new BorderLayout(12, 0), Ui.BG_TOP);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x42346D)),
                BorderFactory.createEmptyBorder(9, 13, 9, 14)));
        header.setPreferredSize(new Dimension(0, 60));

        JPanel identity = new JPanel(new BorderLayout(11, 0));
        identity.setOpaque(false);
        BrandMark mark = new BrandMark();
        mark.setPreferredSize(new Dimension(42, 40));

        JPanel text = new JPanel(new GridLayout(2, 1, 0, 0));
        text.setOpaque(false);
        JLabel title = new JLabel("CLIENT INJECTOR");
        title.setForeground(Ui.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JLabel subtitle = new JLabel("Minecraft 1.8.9  /  1.21.11");
        subtitle.setForeground(Ui.DIM);
        subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 11.5f));
        text.add(title);
        text.add(subtitle);
        identity.add(mark, BorderLayout.WEST);
        identity.add(text, BorderLayout.CENTER);

        statusChip.setIcon(new Ui.DotIcon(Ui.OK, 16));
        statusChip.setIconTextGap(7);
        statusChip.setForeground(Ui.OK);
        statusChip.setBackground(new Color(0x192C30));
        statusChip.setOpaque(true);
        statusChip.setFont(statusChip.getFont().deriveFont(Font.BOLD, 11f));
        statusChip.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x28594B)),
                BorderFactory.createEmptyBorder(6, 11, 6, 12)));

        header.add(identity, BorderLayout.WEST);
        header.add(statusChip, BorderLayout.EAST);
        return header;
    }

    private void setStatus(String text, Color color) {
        statusChip.setText(text);
        statusChip.setForeground(color);
        statusChip.setIcon(new Ui.DotIcon(color, 16));
        statusChip.setBackground(new Color(color.getRed() / 9, color.getGreen() / 9, color.getBlue() / 9));
        statusBar.setText("  " + text + "  ·  " + (selected == null ? "No target selected" : "PID " + selected.pid()));
    }

    private void refresh() {
        if (manager.busy()) return;
        processes.refresh.setEnabled(false);
        injection.inject.setEnabled(false);
        manager.scanning(true);
        statusBar.setText("  Scanning running Java processes…");

        new SwingWorker<List<MinecraftProcess>, Void>() {
            @Override protected List<MinecraftProcess> doInBackground() { return scanner.scan(); }

            @Override protected void done() {
                processes.refresh.setEnabled(true);
                manager.scanning(false);
                try {
                    List<MinecraftProcess> found = get();
                    long count = found.stream().filter(MinecraftProcess::minecraft).count();
                    processes.setProcesses(found);
                    if (count == 0) {
                        log.warn("No Minecraft process found. Start Minecraft 1.8.9 or 1.21.11 and press Refresh.");
                        setStatus("NO TARGET", Ui.WARN);
                    } else if (count > 1) {
                        log.info(count + " Minecraft processes found; select the target process.");
                    }
                    if (found.isEmpty()) onSelect(null);
                } catch (Exception exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    log.error("Process scan failed", cause);
                    setStatus("SCAN FAILED", Ui.ERR);
                }
            }
        }.execute();
    }

    private void onSelect(MinecraftProcess process) {
        selected = process;
        details.show(process);
        if (process != null) {
            manager.select(process);
            log.debug("Selected PID " + process.pid());
            setStatus(process.supported() ? "TARGET READY" : "UNSUPPORTED TARGET",
                    process.supported() ? Ui.OK : Ui.WARN);
        } else {
            setStatus("IDLE", Ui.DIM);
        }
        injection.inject.setEnabled(process != null && process.supported() && !manager.busy());
    }

    private void inject() {
        MinecraftProcess target = selected;
        if (target == null || manager.busy()) return;

        injection.reset();
        injection.inject.setEnabled(false);
        processes.refresh.setEnabled(false);
        log.info("Minecraft " + target.versionId() + " detected (PID " + target.pid() + ").");
        setStatus("INJECTING", Ui.WARN);

        manager.inject(target).whenComplete((success, error) -> SwingUtilities.invokeLater(() -> {
            processes.refresh.setEnabled(true);
            injection.inject.setEnabled(selected != null && selected.supported() && !manager.busy());
            if (error != null) log.error("Injection task failed", error);
        }));
    }

    @Override public void onStatus(InjectionStatus value, int percent, boolean waiting, String detail) {
        SwingUtilities.invokeLater(() -> {
            injection.status(value, percent, waiting, detail);
            Color color = value == InjectionStatus.READY ? Ui.OK
                    : value == InjectionStatus.FAILED ? Ui.ERR : Ui.WARN;
            setStatus(value.name().replace('_', ' '), color);
        });
    }

    @Override public void onStage(String key, String title, StageResult result, String message) {
        SwingUtilities.invokeLater(() -> injection.stage(key, result, message));
    }

    @Override public void onFinished(boolean success, String summary) {
        SwingUtilities.invokeLater(() -> {
            injection.finished(success, summary);
            setStatus(success ? "INJECTION VERIFIED" : "INJECTION FAILED", success ? Ui.OK : Ui.ERR);
        });
    }

    private static final class BrandMark extends javax.swing.JComponent {
        @Override protected void paintComponent(java.awt.Graphics graphics) {
            java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g.setPaint(new java.awt.GradientPaint(0, 0, Ui.ACCENT, w, h, Ui.ACCENT_BRIGHT));
            java.awt.Polygon glyph = new java.awt.Polygon(
                    new int[]{5, 19, 34, 25, 16, 12},
                    new int[]{8, 3, 3, 13, 13, 30}, 6);
            g.fillRoundRect(1, 1, w - 2, h - 2, 13, 13);
            g.setColor(new Color(0x16152B));
            java.awt.Polygon cut = new java.awt.Polygon(
                    new int[]{11, 19, 28, 23, 17, 14},
                    new int[]{8, 8, 8, 16, 16, 29}, 6);
            g.fillPolygon(cut);
            g.setColor(new Color(0xFFFFFF));
            g.setStroke(new java.awt.BasicStroke(2.2f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g.drawLine(12, 17, 24, 17);
            g.dispose();
        }
    }
}
