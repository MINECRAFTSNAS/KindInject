package com.kindinject.injector.ui;

import com.kindinject.injector.logging.InjectorLogger;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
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

/**
 * Live log view. Entries arrive from any thread into a queue; a Swing timer drains it on the EDT
 * in batches, so logging never blocks the injection worker or floods the UI thread.
 */
final class LogPanel extends JPanel implements InjectorLogger.Listener {
    private static final int MAX_CHARS = 2_000_000;
    private final JTextPane pane = new JTextPane();
    private final ConcurrentLinkedQueue<InjectorLogger.Entry> queue = new ConcurrentLinkedQueue<>();
    private final List<InjectorLogger.Entry> all = new ArrayList<>();
    private final JCheckBox autoScroll = new JCheckBox("Auto-scroll", true);
    private final JCheckBox debug = new JCheckBox("Debug", false);

    LogPanel() {
        super(new BorderLayout(0, 6));
        setOpaque(false);
        pane.setEditable(false);
        pane.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        pane.setBackground(new Color(0x0D0F13));
        JScrollPane sp = new JScrollPane(pane);
        sp.setPreferredSize(new java.awt.Dimension(600, 220));
        add(sp, BorderLayout.CENTER);

        JButton clear = new JButton("Clear"), copy = new JButton("Copy"), save = new JButton("Save...");
        clear.addActionListener(e -> { synchronized (all) { all.clear(); } pane.setText(""); });
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(pane.getText()), null));
        save.addActionListener(e -> saveLog());
        debug.addActionListener(e -> rerender());
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tools.setOpaque(false);
        tools.add(clear); tools.add(copy); tools.add(save); tools.add(autoScroll); tools.add(debug);
        add(tools, BorderLayout.SOUTH);

        new Timer(100, e -> drain()).start();
    }

    public void onEntry(InjectorLogger.Entry e) { queue.add(e); }

    private void drain() {
        InjectorLogger.Entry e;
        boolean any = false;
        while ((e = queue.poll()) != null) {
            synchronized (all) { all.add(e); }
            append(e);
            any = true;
        }
        if (any && autoScroll.isSelected()) pane.setCaretPosition(pane.getDocument().getLength());
    }

    private void rerender() {
        pane.setText("");
        List<InjectorLogger.Entry> copy;
        synchronized (all) { copy = new ArrayList<>(all); }
        for (InjectorLogger.Entry e : copy) append(e);
    }

    private void append(InjectorLogger.Entry e) {
        if (e.level() == InjectorLogger.Level.DEBUG && !debug.isSelected()) return;
        StyledDocument doc = pane.getStyledDocument();
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, switch (e.level()) {
            case DEBUG -> Ui.DEBUG;
            case INFO -> Ui.TEXT;
            case SUCCESS -> Ui.OK;
            case WARN -> Ui.WARN;
            case ERROR -> Ui.ERR;
        });
        if (e.level() == InjectorLogger.Level.SUCCESS) StyleConstants.setBold(a, true);
        try {
            if (doc.getLength() > MAX_CHARS) doc.remove(0, doc.getLength() / 4);
            doc.insertString(doc.getLength(), e.format() + "\n", a);
        } catch (BadLocationException ignored) {
            // document trimmed concurrently; next entry renders normally
        }
    }

    private void saveLog() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("injector-log.txt"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        StringBuilder sb = new StringBuilder();
        synchronized (all) { for (InjectorLogger.Entry e : all) sb.append(e.format()).append(System.lineSeparator()); }
        try {
            Files.writeString(fc.getSelectedFile().toPath(), sb.toString(), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not save log: " + ex.getMessage(), "Save log", JOptionPane.ERROR_MESSAGE);
        }
    }
}
