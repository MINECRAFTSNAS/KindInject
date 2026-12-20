package com.kindinject.injector.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

/** Shared look: palette and section card helper. */
final class Ui {
    private Ui() {}

    static final Color BG = new Color(0x111318);
    static final Color CARD = new Color(0x191C23);
    static final Color BORDER = new Color(0x262A33);
    static final Color TEXT = new Color(0xE8E9ED);
    static final Color DIM = new Color(0x8A8F9C);
    static final Color ACCENT = new Color(0x7C5CFF);
    static final Color OK = new Color(0x3DDC97);
    static final Color WARN = new Color(0xF5B841);
    static final Color ERR = new Color(0xFF6B6B);
    static final Color DEBUG = new Color(0x6C7383);

    static JPanel section(String title, JComponent body) {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        JLabel l = new JLabel(title);
        l.setForeground(DIM);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 11f));
        p.add(l, BorderLayout.NORTH);
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER), BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        card.putClientProperty("FlatLaf.style", "arc: 12");
        card.add(body, BorderLayout.CENTER);
        p.add(card, BorderLayout.CENTER);
        return p;
    }
}
