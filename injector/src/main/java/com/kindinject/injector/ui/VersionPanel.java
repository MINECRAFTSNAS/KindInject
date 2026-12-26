package com.kindinject.injector.ui;

import com.kindinject.injector.process.MinecraftProcess;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;

/** Selected-process summary. Extended evidence is kept in the tooltip. */
final class VersionPanel extends JPanel {
    private final JLabel process = valueLabel("Not selected");
    private final JLabel pid = valueLabel("-");
    private final JLabel version = valueLabel("-");
    private final JLabel runtime = valueLabel("-");
    private final JLabel loader = valueLabel("-");
    private final JLabel status = valueLabel("Waiting for target");

    VersionPanel() {
        super(new GridLayout(6, 1, 0, 4));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(1, 0, 1, 0));
        add(row("PROCESS NAME", process));
        add(row("PID", pid));
        add(row("MINECRAFT VERSION", version));
        add(row("JAVA VERSION", runtime));
        add(row("LOADER", loader));
        add(row("STATUS", status));
        show(null);
    }

    void show(MinecraftProcess target) {
        if (target == null) {
            process.setText("Not selected");
            pid.setText("-");
            version.setText("-");
            runtime.setText("-");
            loader.setText("-");
            status.setText("Waiting for target");
            status.setForeground(Ui.DIM);
            setToolTipText("Start Minecraft 1.8.9 or 1.21.11, then press Refresh.");
            return;
        }

        process.setText(safe(target.processName()));
        pid.setText(Long.toString(target.pid()));
        version.setText(target.minecraft() ? safe(target.versionId()) : "Not Minecraft");
        runtime.setText(target.javaMajor() > 0 ? "Java " + target.javaMajor() : safe(target.javaVersion()));
        loader.setText(safe(target.loader()));
        status.setText(safe(target.status()));
        status.setForeground(target.supported() ? Ui.OK : target.minecraft() ? Ui.WARN : Ui.DIM);

        StringBuilder evidence = new StringBuilder();
        append(evidence, "Process", target.processName());
        append(evidence, "VM", target.vmName());
        append(evidence, "Runtime", target.javaHome() != null ? target.javaHome() : target.javaExecutable());
        append(evidence, "Game directory", target.gameDir());
        append(evidence, "Main class", target.mainClass());
        append(evidence, "Evidence", String.join("; ", target.evidence()));
        if (!target.problems().isEmpty()) append(evidence, "Problems", String.join("; ", target.problems()));
        setToolTipText("<html>" + escape(evidence.toString()).replace("\n", "<br>") + "</html>");
    }

    private static JPanel row(String key, JLabel value) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JLabel label = new JLabel(key);
        label.setForeground(Ui.DIM);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 9.8f));
        value.setHorizontalAlignment(JLabel.RIGHT);
        row.add(label, BorderLayout.WEST);
        row.add(value, BorderLayout.CENTER);
        return row;
    }

    private static JLabel valueLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Ui.TEXT);
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 12f));
        return label;
    }

    private static String safe(String value) { return value == null || value.isBlank() ? "-" : value; }

    private static void append(StringBuilder builder, String key, String value) {
        if (builder.length() > 0) builder.append('\n');
        builder.append(key).append(": ").append(safe(value));
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
