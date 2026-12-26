package com.kindinject.injector.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.geom.RoundRectangle2D;

/** Shared visual system for the compact purple-glass injector UI. */
final class Ui {
    private Ui() { }

    static final Color BG = new Color(0x0B0C17);
    static final Color BG_TOP = new Color(0x17182C);
    static final Color CARD = new Color(0x15172A);
    static final Color CARD_ALT = new Color(0x20223A);
    static final Color CARD_HOVER = new Color(0x292B49);
    static final Color BORDER = new Color(0x353252);
    static final Color TEXT = new Color(0xF4F1FF);
    static final Color DIM = new Color(0xAAA6C9);
    static final Color ACCENT = new Color(0x914BFF);
    static final Color ACCENT_BRIGHT = new Color(0xC05CFF);
    static final Color OK = new Color(0x45E0A2);
    static final Color WARN = new Color(0xFFC36B);
    static final Color ERR = new Color(0xFF718F);
    static final Color DEBUG = new Color(0x7C829E);
    static final Color TERMINAL = new Color(0x0D0F1B);

    static JPanel section(String title, JComponent body) {
        JPanel outer = new JPanel(new BorderLayout(0, 7));
        outer.setOpaque(false);

        JLabel heading = new JLabel(title.toUpperCase());
        heading.setForeground(DIM);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 10.5f));
        heading.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        outer.add(heading, BorderLayout.NORTH);

        SurfacePanel card = new SurfacePanel(new BorderLayout());
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createEmptyBorder(10, 11, 10, 11));
        body.setOpaque(false);
        card.add(body, BorderLayout.CENTER);
        outer.add(card, BorderLayout.CENTER);
        return outer;
    }

    static SurfacePanel surface(LayoutManager layout, Color color) {
        SurfacePanel panel = new SurfacePanel(layout);
        panel.setBackground(color);
        return panel;
    }

    static void styleButton(JComponent component, boolean primary) {
        component.putClientProperty("JButton.buttonType", "roundRect");
        component.putClientProperty("FlatLaf.style", "arc: 12; focusWidth: 0; innerFocusWidth: 0");
        component.setBackground(primary ? ACCENT : CARD_ALT);
        component.setForeground(TEXT);
        component.setFont(component.getFont().deriveFont(Font.BOLD, 11.5f));
        if (component instanceof javax.swing.AbstractButton button) {
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(primary ? new Color(0xA76CFF) : BORDER),
                    BorderFactory.createEmptyBorder(5, 12, 5, 12)));
            button.setFocusPainted(false);
            button.setOpaque(true);
        }
    }

    static void styleCheckBox(javax.swing.JCheckBox box) {
        box.setOpaque(false);
        box.setForeground(DIM);
        box.setFont(box.getFont().deriveFont(Font.PLAIN, 10.5f));
        box.setFocusPainted(false);
    }

    static JLabel smallLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(DIM);
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 10.5f));
        return label;
    }

    static Color statusColor(String status) {
        if (status == null) return DIM;
        String value = status.toUpperCase();
        if (value.contains("READY") || value.contains("SUCCESS") || value.contains("VERIFIED")) return OK;
        if (value.contains("FAIL") || value.contains("ERROR") || value.contains("UNAVAILABLE")) return ERR;
        if (value.contains("WARN") || value.contains("UNSUPPORTED") || value.contains("INJECT")) return WARN;
        return DIM;
    }

    /** Rounded gradient card; child Swing components are painted above it. */
    static class SurfacePanel extends JPanel {
        private int arc = 16;

        SurfacePanel(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        void setArc(int arc) { this.arc = arc; repaint(); }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            if (w > 0 && h > 0) {
                Color base = getBackground() == null ? CARD : getBackground();
                g.setPaint(new GradientPaint(0, 0, base.brighter(), 0, h, base));
                RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f,
                        w - 1f, h - 1f, arc, arc);
                g.fill(shape);
                g.setColor(BORDER);
                g.draw(shape);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    /** Compact progress bar with a purple gradient and a truthful waiting animation. */
    static final class GradientProgressBar extends JProgressBar {
        private final Timer timer;
        private int travel;
        private boolean forward = true;

        GradientProgressBar() {
            super(0, 100);
            setOpaque(false);
            setBorderPainted(false);
            setStringPainted(false);
            setPreferredSize(new Dimension(100, 14));
            timer = new Timer(28, event -> {
                travel += forward ? 7 : -7;
                if (travel >= 100) forward = false;
                if (travel <= 0) forward = true;
                repaint();
            });
        }

        @Override
        public void setIndeterminate(boolean value) {
            super.setIndeterminate(value);
            if (timer != null) {
                if (value && isShowing()) timer.start();
                else timer.stop();
            }
            repaint();
        }

        @Override
        public void addNotify() {
            super.addNotify();
            if (isIndeterminate()) timer.start();
        }

        @Override
        public void removeNotify() {
            timer.stop();
            super.removeNotify();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int arc = h;
            g.setColor(CARD_ALT);
            g.fillRoundRect(0, 0, w, h, arc, arc);
            g.setColor(BORDER);
            g.drawRoundRect(0, 0, Math.max(0, w - 1), Math.max(0, h - 1), arc, arc);

            int x;
            int fillWidth;
            if (isIndeterminate()) {
                fillWidth = Math.max(35, w / 3);
                x = (int) ((w - fillWidth) * (travel / 100.0));
            } else {
                fillWidth = (int) (w * getPercentComplete());
                x = 0;
            }
            if (fillWidth > 0) {
                g.setClip(new RoundRectangle2D.Float(0, 0, w, h, arc, arc));
                g.setPaint(new GradientPaint(x, 0, ACCENT, x + Math.max(1, fillWidth), h, ACCENT_BRIGHT));
                g.fillRoundRect(x, 0, fillWidth, h, arc, arc);
            }

            g.setClip(null);
            g.dispose();
        }
    }

    static final class DotIcon implements javax.swing.Icon {
        private final Color color;
        private final int size;
        DotIcon(Color color, int size) { this.color = color; this.size = size; }
        @Override public int getIconWidth() { return size; }
        @Override public int getIconHeight() { return size; }
        @Override public void paintIcon(java.awt.Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 45));
            g.fillOval(x, y, size, size);
            g.setColor(color);
            int inset = Math.max(3, size / 4);
            g.fillOval(x + inset, y + inset, size - inset * 2, size - inset * 2);
            g.dispose();
        }
    }
}
