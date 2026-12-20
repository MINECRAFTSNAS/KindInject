package com.kindinject.injector.ui;

import com.kindinject.injector.process.MinecraftProcess;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Font;

/** Details and evidence for the selected process. */
final class VersionPanel extends JPanel {
    private final JTextArea area = new JTextArea(7, 40);

    VersionPanel() {
        super(new BorderLayout());
        setOpaque(false);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setBackground(Ui.CARD);
        area.setForeground(Ui.TEXT);
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(null);
        add(sp, BorderLayout.CENTER);
        show(null);
    }

    void show(MinecraftProcess p) {
        if (p == null) { area.setText("No process selected.\nStart Minecraft 1.8.9 or 1.21.11, then press Refresh."); return; }
        StringBuilder sb = new StringBuilder();
        line(sb, "Process Name", p.processName());
        line(sb, "PID", String.valueOf(p.pid()));
        line(sb, "Minecraft Version", p.minecraft() ? p.versionId() : "not Minecraft");
        line(sb, "Java Version", p.javaVersion() + "  (" + p.vmName() + ")");
        line(sb, "Runtime Path", p.javaHome() != null ? p.javaHome() : p.javaExecutable());
        line(sb, "Game Directory", p.gameDir());
        line(sb, "Loader", p.loader());
        line(sb, "Status", p.status());
        line(sb, "Evidence", String.join("; ", p.evidence()));
        if (!p.problems().isEmpty()) line(sb, "Problems", String.join("; ", p.problems()));
        area.setText(sb.toString());
        area.setCaretPosition(0);
    }

    private static void line(StringBuilder sb, String k, String v) {
        sb.append(String.format("%-18s %s%n", k, v == null ? "-" : v));
    }
}
