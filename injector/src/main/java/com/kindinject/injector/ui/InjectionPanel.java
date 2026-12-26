package com.kindinject.injector.ui;

import com.kindinject.common.Stage;
import com.kindinject.common.StageResult;
import com.kindinject.injector.attach.InjectionManager;
import com.kindinject.injector.attach.InjectionStatus;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

/** Injection area with deliberately separated action, progress and verification rows. */
final class InjectionPanel extends JPanel {
    final JButton inject = new JButton("INJECT");
    private final Ui.GradientProgressBar bar = new Ui.GradientProgressBar();
    private final JLabel headline = new JLabel("Select a Minecraft process");
    private final JLabel stage = new JLabel("Waiting for target JVM");
    private final JLabel percent = new JLabel("0%");
    private final Map<String, JLabel> rows = new LinkedHashMap<>();

    InjectionPanel() {
        super();
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));

        headline.setFont(headline.getFont().deriveFont(Font.BOLD, 14f));
        headline.setForeground(Ui.TEXT);
        stage.setFont(stage.getFont().deriveFont(Font.PLAIN, 11.5f));
        stage.setForeground(Ui.DIM);
        percent.setFont(percent.getFont().deriveFont(Font.BOLD, 11.5f));
        percent.setForeground(Ui.TEXT);
        percent.setHorizontalAlignment(JLabel.RIGHT);

        Ui.styleButton(inject, true);
        inject.setPreferredSize(new Dimension(116, 38));
        inject.setMinimumSize(new Dimension(116, 38));
        inject.setMaximumSize(new Dimension(116, 38));

        // Row 1: action/title only. The button never shares a row with the progress meter.
        JPanel titleBlock = new JPanel(new BorderLayout(12, 0));
        titleBlock.setOpaque(false);
        titleBlock.setAlignmentX(LEFT_ALIGNMENT);
        titleBlock.setPreferredSize(new Dimension(900, 52));
        titleBlock.setMinimumSize(new Dimension(0, 52));
        titleBlock.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));

        JPanel titleText = new JPanel(new java.awt.GridLayout(2, 1, 0, 2));
        titleText.setOpaque(false);
        JPanel headlineRow = new JPanel(new BorderLayout(9, 0));
        headlineRow.setOpaque(false);
        JLabel bolt = new JLabel("ϟ");
        bolt.setForeground(Ui.ACCENT_BRIGHT);
        bolt.setFont(bolt.getFont().deriveFont(Font.BOLD, 24f));
        bolt.setBorder(BorderFactory.createEmptyBorder(0, 3, 0, 5));
        headlineRow.add(bolt, BorderLayout.WEST);
        headlineRow.add(headline, BorderLayout.CENTER);
        titleText.add(headlineRow);
        titleText.add(stage);

        JPanel actionSlot = new JPanel(new BorderLayout());
        actionSlot.setOpaque(false);
        actionSlot.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 0));
        actionSlot.add(inject, BorderLayout.CENTER);
        titleBlock.add(titleText, BorderLayout.CENTER);
        titleBlock.add(actionSlot, BorderLayout.EAST);
        add(titleBlock);

        // A visible divider separates the action button from the progress meter below.
        add(Box.createVerticalStrut(7));
        JPanel separator = new JPanel();
        separator.setOpaque(true);
        separator.setBackground(Ui.BORDER);
        separator.setAlignmentX(LEFT_ALIGNMENT);
        separator.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        add(separator);
        add(Box.createVerticalStrut(8));

        // Row 2: progress caption and percentage, followed by a full-width meter.
        JPanel progressCaption = new JPanel(new BorderLayout());
        progressCaption.setOpaque(false);
        progressCaption.setAlignmentX(LEFT_ALIGNMENT);
        progressCaption.setMaximumSize(new Dimension(Integer.MAX_VALUE, 17));
        JLabel caption = new JLabel("INJECTION PROGRESS");
        caption.setFont(caption.getFont().deriveFont(Font.BOLD, 9.5f));
        caption.setForeground(Ui.DIM);
        progressCaption.add(caption, BorderLayout.WEST);
        progressCaption.add(percent, BorderLayout.EAST);
        add(progressCaption);
        add(Box.createVerticalStrut(5));

        bar.setPreferredSize(new Dimension(500, 16));
        bar.setMinimumSize(new Dimension(140, 16));
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 16));
        bar.setAlignmentX(LEFT_ALIGNMENT);
        add(bar);

        add(Box.createVerticalStrut(9));

        // Row 3: checklist. Fixed row height keeps it readable in compact windows.
        int itemCount = 3 + Stage.values().length;
        int checklistRows = Math.max(1, (itemCount + 2) / 3);
        final int checklistRowHeight = 36;
        final int checklistRowGap = 6;
        int checklistHeight = checklistRows * checklistRowHeight
                + Math.max(0, checklistRows - 1) * checklistRowGap;

        JPanel checklist = new JPanel(new java.awt.GridLayout(checklistRows, 3, 9, checklistRowGap));
        checklist.setOpaque(false);
        checklist.setAlignmentX(LEFT_ALIGNMENT);
        checklist.setPreferredSize(new Dimension(900, checklistHeight));
        checklist.setMinimumSize(new Dimension(0, checklistHeight));
        checklist.setMaximumSize(new Dimension(Integer.MAX_VALUE, checklistHeight));
        addRow(checklist, InjectionManager.LOCAL_VALIDATE, "Target validated");
        addRow(checklist, InjectionManager.LOCAL_ATTACH, "JVM attach");
        addRow(checklist, InjectionManager.LOCAL_LOAD, "Agent loaded");
        for (Stage value : Stage.values()) {
            addRow(checklist, value.name(), value.title() + (value.required() ? "" : " · optional"));
        }
        add(checklist);

        // Total height follows the number of verification rows, preventing clipped labels
        // when additional Stage entries are introduced in the common module.
        int contentHeight = 115 + checklistHeight + 4;
        setPreferredSize(new Dimension(700, contentHeight));
        setMinimumSize(new Dimension(300, contentHeight));
    }

    private void addRow(JPanel list, String key, String title) {
        JLabel label = new JLabel(title, new Ui.DotIcon(Ui.DEBUG, 15), SwingConstants.LEFT);
        label.setForeground(Ui.DIM);
        // Use a normal UI sans-serif face and a slightly larger size: the previous
        // 11.5pt labels looked cramped and became clipped in the short fixed-height grid.
        label.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        label.setHorizontalAlignment(SwingConstants.LEFT);
        label.setVerticalAlignment(SwingConstants.CENTER);
        label.setIconTextGap(9);
        label.setToolTipText(title);
        label.setOpaque(true);
        label.setBackground(new Color(0x1B1D32));
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x353252)),
                BorderFactory.createEmptyBorder(5, 10, 5, 9)));
        label.putClientProperty("title", title);
        rows.put(key, label);
        list.add(label);
    }

    void reset() {
        for (JLabel label : rows.values()) {
            label.setText((String) label.getClientProperty("title"));
            label.setIcon(new Ui.DotIcon(Ui.DEBUG, 15));
            label.setForeground(Ui.DIM);
            label.setToolTipText(null);
        }
        bar.setValue(0);
        percent.setText("0%");
        bar.setIndeterminate(false);
        headline.setText("Preparing injection...");
        headline.setForeground(Ui.TEXT);
        stage.setText("Validating selected target");
    }

    void status(InjectionStatus value, int progress, boolean waiting, String detail) {
        headline.setText(detail == null || detail.isBlank() ? value.title() : detail);
        stage.setText("CURRENT STAGE  ·  " + value.title());
        int safePercent = Math.max(0, Math.min(100, progress));
        bar.setValue(safePercent);
        percent.setText(waiting ? "WAITING" : safePercent + "%");
        bar.setIndeterminate(waiting);
        if (value == InjectionStatus.READY) headline.setForeground(Ui.OK);
        else if (value == InjectionStatus.FAILED) headline.setForeground(Ui.ERR);
        else headline.setForeground(Ui.TEXT);
    }

    void stage(String key, StageResult result, String message) {
        JLabel label = rows.get(key);
        if (label == null) return;
        Color color = switch (result) {
            case OK -> Ui.OK;
            case FAIL -> Ui.ERR;
            case WARN -> Ui.WARN;
            default -> Ui.DEBUG;
        };
        label.setIcon(new Ui.DotIcon(color, 15));
        label.setForeground(result == StageResult.OK || result == StageResult.FAIL || result == StageResult.WARN ? color : Ui.DIM);
        label.setToolTipText(message);
    }

    void finished(boolean success, String summary) {
        bar.setIndeterminate(false);
        percent.setText(success ? "100%" : percent.getText());
        headline.setText(summary);
        headline.setForeground(success ? Ui.OK : Ui.ERR);
        if (success) bar.setValue(100);
    }
}
