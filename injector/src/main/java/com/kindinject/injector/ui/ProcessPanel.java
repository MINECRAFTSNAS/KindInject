package com.kindinject.injector.ui;

import com.kindinject.injector.process.MinecraftProcess;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Table of scanned JVMs with Refresh. Selection is reported to the window. */
final class ProcessPanel extends JPanel {
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    final JButton refresh = new JButton("Refresh");

    ProcessPanel(Consumer<MinecraftProcess> onSelect) {
        super(new BorderLayout(0, 8));
        setOpaque(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(false);
        table.setShowVerticalLines(false);
        table.getColumnModel().getColumn(1).setMaxWidth(80);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, false, row, col);
                MinecraftProcess p = model.rows.get(row);
                if (col == 6 && !sel) c.setForeground(p.supported() ? Ui.OK : p.minecraft() ? Ui.WARN : Ui.DIM);
                else if (!sel) c.setForeground(p.minecraft() ? Ui.TEXT : Ui.DIM);
                return c;
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int r = table.getSelectedRow();
            onSelect.accept(r < 0 ? null : model.rows.get(table.convertRowIndexToModel(r)));
        });
        JScrollPane sp = new JScrollPane(table);
        sp.setPreferredSize(new java.awt.Dimension(600, 130));
        add(sp, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        buttons.add(refresh);
        add(buttons, BorderLayout.SOUTH);
    }

    void setProcesses(List<MinecraftProcess> list) {
        long keep = selectedPid();
        model.rows = new ArrayList<>(list);
        model.fireTableDataChanged();
        int select = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).pid() == keep) select = i;
        }
        if (select < 0) for (int i = 0; i < list.size(); i++) if (list.get(i).supported()) { select = i; break; }
        if (select < 0 && !list.isEmpty() && list.get(0).minecraft()) select = 0;
        if (select >= 0) table.setRowSelectionInterval(select, select);
    }

    private long selectedPid() {
        int r = table.getSelectedRow();
        return r < 0 ? -1 : model.rows.get(r).pid();
    }

    private static final class Model extends AbstractTableModel {
        private static final String[] COLS = { "Process", "PID", "Minecraft", "Java", "Loader", "Main class", "Status" };
        List<MinecraftProcess> rows = new ArrayList<>();
        public int getRowCount() { return rows.size(); }
        public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }
        public Object getValueAt(int r, int c) {
            MinecraftProcess p = rows.get(r);
            return switch (c) {
                case 0 -> p.processName();
                case 1 -> p.pid();
                case 2 -> p.minecraft() ? p.versionId() : "-";
                case 3 -> p.javaMajor() > 0 ? "Java " + p.javaMajor() : p.javaVersion();
                case 4 -> p.loader();
                case 5 -> p.mainClass();
                default -> p.status();
            };
        }
    }
}
