package com.kindinject.injector.ui;

import com.kindinject.injector.logging.InjectorLogger;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/** Dark terminal-style live log. Worker threads enqueue; a Swing timer renders on the EDT. */
final class LogPanel extends JPanel implements InjectorLogger.Listener {
    private static final int MAX_CHARS = 1_000_000;
    private static final int MAX_HISTORY = 12_000;
    private static final int MAX_PENDING = 8_000;
    private static final int DRAIN_BATCH = 250;

    private final JTextPane pane = new JTextPane();
    private final ConcurrentLinkedQueue<InjectorLogger.Entry> queue = new ConcurrentLinkedQueue<>();
    private final AtomicInteger pending = new AtomicInteger();
    private final List<InjectorLogger.Entry> all = new ArrayList<>();
    private final JCheckBox autoScroll = new JCheckBox("Auto-scroll", true);
    private final JCheckBox debug = new JCheckBox("Debug", false);
    private final Timer drainTimer;

    LogPanel() {
        super(new BorderLayout(0, 8));
        setOpaque(false);

        JPanel terminalHeader = new JPanel(new BorderLayout());
        terminalHeader.setOpaque(false);
        JPanel live = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        live.setOpaque(false);
        JLabel led = new JLabel("●");
        led.setForeground(Ui.OK);
        led.setFont(led.getFont().deriveFont(10f));
        JLabel liveText = new JLabel("LIVE OUTPUT");
        liveText.setForeground(Ui.DIM);
        liveText.setFont(liveText.getFont().deriveFont(Font.BOLD, 10f));
        live.add(led);
        live.add(liveText);
        terminalHeader.add(live, BorderLayout.WEST);
        JLabel format = new JLabel("TIMESTAMPED  ·  UTF-8");
        format.setForeground(Ui.DEBUG);
        format.setFont(format.getFont().deriveFont(Font.PLAIN, 9.5f));
        terminalHeader.add(format, BorderLayout.EAST);
        add(terminalHeader, BorderLayout.NORTH);

        pane.setEditable(false);
        pane.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        pane.setBackground(Ui.TERMINAL);
        pane.setForeground(Ui.TEXT);
        pane.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        pane.setCaretColor(Ui.ACCENT_BRIGHT);
        pane.setSelectionColor(new Color(0x4A3975));
        pane.setSelectedTextColor(Color.WHITE);

        JScrollPane scroll = new JScrollPane(pane);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0x34304F)));
        scroll.getViewport().setBackground(Ui.TERMINAL);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setBackground(Ui.TERMINAL);
        scroll.getVerticalScrollBar().setForeground(new Color(0x5C4A89));
        add(scroll, BorderLayout.CENTER);

        JButton clear = new JButton("Clear");
        JButton copy = new JButton("Copy");
        JButton save = new JButton("Save…");
        for (JButton button : List.of(clear, copy, save)) Ui.styleButton(button, false);
        clear.addActionListener(event -> clearLog());
        copy.addActionListener(event -> copyLog());
        save.addActionListener(event -> saveLog());

        Ui.styleCheckBox(autoScroll);
        Ui.styleCheckBox(debug);
        debug.addActionListener(event -> rerender());

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        tools.setOpaque(false);
        tools.add(clear);
        tools.add(copy);
        tools.add(save);
        tools.add(autoScroll);
        tools.add(debug);
        add(tools, BorderLayout.SOUTH);

        drainTimer = new Timer(85, event -> drain());
        drainTimer.setCoalesce(true);
        drainTimer.start();
    }

    @Override
    public void onEntry(InjectorLogger.Entry entry) {
        if (entry == null) return;
        queue.add(entry);
        int size = pending.incrementAndGet();
        if (size > MAX_PENDING) {
            InjectorLogger.Entry discarded = queue.poll();
            if (discarded != null) pending.decrementAndGet();
        }
    }

    private void drain() {
        InjectorLogger.Entry entry;
        boolean any = false;
        int count = 0;
        while (count++ < DRAIN_BATCH && (entry = queue.poll()) != null) {
            pending.decrementAndGet();
            synchronized (all) {
                all.add(entry);
                if (all.size() > MAX_HISTORY) all.subList(0, all.size() - MAX_HISTORY).clear();
            }
            append(entry);
            any = true;
        }
        if (any && autoScroll.isSelected()) pane.setCaretPosition(pane.getDocument().getLength());
    }

    private void clearLog() {
        queue.clear();
        pending.set(0);
        synchronized (all) { all.clear(); }
        pane.setText("");
    }

    private void copyLog() {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(pane.getText()), null);
        } catch (IllegalStateException | java.awt.HeadlessException exception) {
            JOptionPane.showMessageDialog(this, "Clipboard is unavailable: " + exception.getMessage(),
                    "Copy log", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void rerender() {
        pane.setText("");
        List<InjectorLogger.Entry> snapshot;
        synchronized (all) { snapshot = new ArrayList<>(all); }
        for (InjectorLogger.Entry entry : snapshot) append(entry);
        if (autoScroll.isSelected()) pane.setCaretPosition(pane.getDocument().getLength());
    }

    private void append(InjectorLogger.Entry entry) {
        if (entry.level() == InjectorLogger.Level.DEBUG && !debug.isSelected()) return;
        StyledDocument document = pane.getStyledDocument();
        SimpleAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setForeground(attributes, switch (entry.level()) {
            case DEBUG -> Ui.DEBUG;
            case INFO -> new Color(0xD7D6E8);
            case SUCCESS -> Ui.OK;
            case WARN -> Ui.WARN;
            case ERROR -> Ui.ERR;
        });
        StyleConstants.setFontFamily(attributes, Font.MONOSPACED);
        StyleConstants.setFontSize(attributes, 12);
        if (entry.level() == InjectorLogger.Level.SUCCESS || entry.level() == InjectorLogger.Level.ERROR) {
            StyleConstants.setBold(attributes, true);
        }
        try {
            if (document.getLength() > MAX_CHARS) {
                int remove = Math.max(1, document.getLength() - (MAX_CHARS * 3 / 4));
                document.remove(0, remove);
            }
            document.insertString(document.getLength(), entry.format() + "\n", attributes);
        } catch (BadLocationException ignored) {
            // Continue on the next entry if the document was trimmed.
        }
    }

    private void saveLog() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("injector-log.txt"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        StringBuilder text = new StringBuilder();
        synchronized (all) {
            for (InjectorLogger.Entry entry : all) {
                text.append(entry.format()).append(System.lineSeparator());
            }
        }
        try {
            Files.writeString(chooser.getSelectedFile().toPath(), text.toString(), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, "Could not save log: " + exception.getMessage(),
                    "Save log", JOptionPane.ERROR_MESSAGE);
        }
    }

    void close() { drainTimer.stop(); }
}
