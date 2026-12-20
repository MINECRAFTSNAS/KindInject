package com.kindinject.injector.ui;

import com.kindinject.common.Stage;
import com.kindinject.common.StageResult;
import com.kindinject.injector.attach.InjectionManager;
import com.kindinject.injector.attach.InjectionStatus;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.Map;

/** Progress bar driven only by verified steps, the current stage and a per-stage checklist. */
final class InjectionPanel extends JPanel {
    final JButton inject = new JButton("Inject");
    private final JProgressBar bar = new JProgressBar(0, 100);
    private final JLabel headline = new JLabel("Idle");
    private final JLabel stage = new JLabel("Current Stage: -");
    private final Map<String, JLabel> rows = new LinkedHashMap<>();

    InjectionPanel() {
        super(new BorderLayout(12, 8));
        setOpaque(false);
        headline.setFont(headline.getFont().deriveFont(Font.BOLD, 15f));
        headline.setForeground(Ui.TEXT);
        stage.setForeground(Ui.DIM);
        bar.setStringPainted(true);
        bar.setString("0%");
        inject.putClientProperty("JButton.buttonType", "roundRect");
        inject.setBackground(Ui.ACCENT);
        inject.setForeground(Color.WHITE);
        inject.setFont(inject.getFont().deriveFont(Font.BOLD, 13f));

        JPanel top = new JPanel(new BorderLayout(8, 6));
        top.setOpaque(false);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(headline);
        text.add(stage);
        top.add(text, BorderLayout.CENTER);
        top.add(inject, BorderLayout.EAST);
        top.add(bar, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        JPanel list = new JPanel(new GridLayout(0, 2, 12, 2));
        list.setOpaque(false);
        list.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        addRow(list, InjectionManager.LOCAL_VALIDATE, "Target validated");
        addRow(list, InjectionManager.LOCAL_ATTACH, "JVM attach");
        addRow(list, InjectionManager.LOCAL_LOAD, "Agent load");
        for (Stage s : Stage.values()) addRow(list, s.name(), s.title() + (s.required() ? "" : " (optional)"));
        add(list, BorderLayout.CENTER);
    }

    private void addRow(JPanel list, String key, String title) {
        JLabel l = new JLabel("\u25CB  " + title);
        l.setForeground(Ui.DIM);
        l.putClientProperty("title", title);
        rows.put(key, l);
        list.add(l);
    }

    void reset() {
        for (JLabel l : rows.values()) { l.setText("\u25CB  " + l.getClientProperty("title")); l.setForeground(Ui.DIM); l.setToolTipText(null); }
        bar.setValue(0);
        bar.setString("0%");
        bar.setIndeterminate(false);
        headline.setForeground(Ui.TEXT);
    }

    void status(InjectionStatus s, int percent, boolean waiting, String detail) {
        headline.setText(detail);
        stage.setText("Current Stage: " + s.title());
        bar.setValue(percent);
        bar.setIndeterminate(waiting); // waiting on the target JVM: no invented progress
        bar.setString(percent + "%");
        if (s == InjectionStatus.READY) headline.setForeground(Ui.OK);
        else if (s == InjectionStatus.FAILED) headline.setForeground(Ui.ERR);
        else headline.setForeground(Ui.TEXT);
    }

    void stage(String key, StageResult r, String msg) {
        JLabel l = rows.get(key);
        if (l == null) return;
        String mark = switch (r) { case OK -> "\u2714"; case FAIL -> "\u2716"; case WARN -> "\u26A0"; default -> "\u2022"; };
        l.setText(mark + "  " + l.getClientProperty("title"));
        l.setForeground(switch (r) { case OK -> Ui.OK; case FAIL -> Ui.ERR; case WARN -> Ui.WARN; default -> Ui.TEXT; });
        l.setToolTipText(msg);
    }

    void finished(boolean ok, String summary) {
        bar.setIndeterminate(false);
        headline.setText(summary);
        headline.setForeground(ok ? Ui.OK : Ui.ERR);
    }
}
