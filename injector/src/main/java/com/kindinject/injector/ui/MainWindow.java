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
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.List;

/** CLIENT INJECTOR main window. All Swing work on the EDT; scanning and injection on workers. */
public final class MainWindow extends JFrame implements InjectionManager.Listener {
    private final InjectorLogger log;
    private final InjectionManager manager;
    private final ProcessScanner scanner;
    private final ProcessPanel processes = new ProcessPanel(this::onSelect);
    private final VersionPanel details = new VersionPanel();
    private final InjectionPanel injection = new InjectionPanel();
    private final LogPanel logs = new LogPanel();
    private final JLabel statusBar = new JLabel("Status: IDLE");
    private MinecraftProcess selected;

    public static void launch(InjectorLogger log, File agentJar, String attachProblem) {
        FlatDarkLaf.setup();
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("ProgressBar.arc", 8);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("Panel.background", Ui.BG);
        SwingUtilities.invokeLater(() -> {
            MainWindow w = new MainWindow(log, agentJar);
            w.setVisible(true);
            log.info("CLIENT INJECTOR started. Agent: " + agentJar.getAbsolutePath() + (agentJar.isFile() ? "" : " (MISSING)"));
            log.info("Injector log file: " + (log.file() == null ? "-" : log.file().getAbsolutePath()));
            if (attachProblem != null) { log.error(attachProblem); w.injection.inject.setEnabled(false); }
            else w.refresh();
        });
    }

    private MainWindow(InjectorLogger log, File agentJar) {
        super("CLIENT INJECTOR");
        this.log = log;
        this.manager = new InjectionManager(log, agentJar);
        this.scanner = new ProcessScanner(log, new RuntimeDetector());
        manager.setListener(this);
        log.addListener(logs);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Ui.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 10, 18));

        JLabel title = new JLabel("CLIENT INJECTOR");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
        title.setForeground(Ui.TEXT);
        JLabel subtitle = new JLabel("Minecraft 1.8.9 / 1.21.11 runtime agent loader");
        subtitle.setForeground(Ui.DIM);
        JPanel head = new JPanel(new GridLayout(2, 1));
        head.setOpaque(false);
        head.add(title);
        head.add(subtitle);
        root.add(head, BorderLayout.NORTH);

        JPanel upper = new JPanel(new GridLayout(1, 2, 12, 0));
        upper.setOpaque(false);
        upper.add(Ui.section("MINECRAFT PROCESS", processes));
        upper.add(Ui.section("TARGET DETAILS", details));
        JPanel mid = new JPanel(new BorderLayout(0, 12));
        mid.setOpaque(false);
        mid.add(upper, BorderLayout.NORTH);
        mid.add(Ui.section("INJECTION PROGRESS", injection), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, mid, Ui.section("INJECTION LOG", logs));
        split.setResizeWeight(0.55);
        split.setBorder(null);
        split.setOpaque(false);
        root.add(split, BorderLayout.CENTER);

        statusBar.setForeground(Ui.DIM);
        root.add(statusBar, BorderLayout.SOUTH);
        setContentPane(root);

        processes.refresh.addActionListener(e -> refresh());
        injection.inject.addActionListener(e -> inject());
        injection.inject.setEnabled(false);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { manager.shutdown(); log.close(); System.exit(0); }
        });
        setMinimumSize(new Dimension(900, 680));
        setSize(1120, 820);
        setLocationRelativeTo(null);
    }

    private void refresh() {
        if (manager.busy()) return;
        processes.refresh.setEnabled(false);
        injection.inject.setEnabled(false);
        manager.scanning(true);
        new SwingWorker<List<MinecraftProcess>, Void>() {
            @Override protected List<MinecraftProcess> doInBackground() { return scanner.scan(); }
            @Override protected void done() {
                processes.refresh.setEnabled(true);
                manager.scanning(false);
                try {
                    List<MinecraftProcess> list = get();
                    long mc = list.stream().filter(MinecraftProcess::minecraft).count();
                    if (mc == 0) log.warn("No Minecraft process found. Start Minecraft (vanilla 1.8.9 or 1.21.11) and press Refresh.");
                    else if (mc > 1) log.info(mc + " Minecraft processes found; select the one to inject.");
                    processes.setProcesses(list);
                    if (list.isEmpty()) onSelect(null);
                } catch (Exception ex) {
                    log.error("Process scan failed", ex.getCause() == null ? ex : ex.getCause());
                }
            }
        }.execute();
    }

    private void onSelect(MinecraftProcess p) {
        selected = p;
        details.show(p);
        if (p != null) {
            manager.select(p);
            log.debug("Selected PID " + p.pid());
        }
        injection.inject.setEnabled(p != null && p.supported() && !manager.busy());
    }

    private void inject() {
        MinecraftProcess p = selected;
        if (p == null || manager.busy()) return;
        injection.reset();
        injection.inject.setEnabled(false);
        processes.refresh.setEnabled(false);
        log.info("Minecraft " + p.versionId() + " detected (PID " + p.pid() + ").");
        manager.inject(p).whenComplete((ok, err) -> SwingUtilities.invokeLater(() -> {
            processes.refresh.setEnabled(true);
            injection.inject.setEnabled(selected != null && selected.supported());
            if (err != null) log.error("Injection task failed", err);
        }));
    }

    // ---- InjectionManager.Listener (any thread) -------------------------------------------------

    public void onStatus(InjectionStatus s, int percent, boolean waiting, String detail) {
        SwingUtilities.invokeLater(() -> {
            injection.status(s, percent, waiting, detail);
            statusBar.setText("Status: " + s.name());
        });
    }

    public void onStage(String key, String title, StageResult result, String message) {
        SwingUtilities.invokeLater(() -> injection.stage(key, result, message));
    }

    public void onFinished(boolean success, String summary) {
        SwingUtilities.invokeLater(() -> injection.finished(success, summary));
    }
}
