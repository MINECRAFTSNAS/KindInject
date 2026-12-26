package com.kindinject.injector.ui;

import com.kindinject.injector.process.MinecraftProcess;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Process picker styled to resemble the process card in the visual reference. */
final class ProcessPanel extends JPanel {
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    final JButton refresh = new JButton("Refresh");

    ProcessPanel(Consumer<MinecraftProcess> onSelect) {
        super(new BorderLayout(0, 7));
        setOpaque(false);

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel description = new JLabel("Select a running Minecraft process");
        description.setForeground(Ui.DIM);
        description.setFont(description.getFont().deriveFont(11.5f));
        Ui.styleButton(refresh, false);
        refresh.setPreferredSize(new java.awt.Dimension(88, 28));
        top.add(description, BorderLayout.CENTER);
        JPanel action = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        action.setOpaque(false);
        action.add(refresh);
        top.add(action, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(30);
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(false);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new java.awt.Dimension(0, 1));
        table.setAutoCreateRowSorter(false);
        table.setSelectionBackground(new Color(0x3B2D64));
        table.setSelectionForeground(Ui.TEXT);
        table.setBackground(Ui.CARD);
        table.setForeground(Ui.TEXT);
        table.setFont(table.getFont().deriveFont(12f));
        table.setGridColor(Ui.BORDER);
        table.setRowMargin(2);
        table.setFocusable(false);

        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setResizingAllowed(true);
        table.getTableHeader().setPreferredSize(new java.awt.Dimension(10, 27));
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(java.awt.Font.BOLD, 10.5f));
        table.getTableHeader().setOpaque(true);
        table.getTableHeader().setBackground(new Color(0x1B1D33));
        table.getTableHeader().setForeground(Ui.DIM);
        table.getTableHeader().setDefaultRenderer((source, value, selected, focus, row, column) -> {
            JLabel label = new JLabel(value == null ? "" : value.toString());
            label.setOpaque(true);
            label.setBackground(new Color(0x1B1D33));
            label.setForeground(Ui.DIM);
            label.setFont(source.getFont().deriveFont(java.awt.Font.BOLD, 10.5f));
            label.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 5));
            return label;
        });
        table.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER));

        int[] widths = { 112, 62, 130, 78, 86 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(1).setMaxWidth(76);

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable target, Object value,
                    boolean selected, boolean focus, int row, int column) {
                Component component = super.getTableCellRendererComponent(
                        target, value, selected, false, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                setOpaque(true);
                if (selected) {
                    component.setBackground(new Color(0x3B2D64));
                    component.setForeground(Ui.TEXT);
                } else {
                    component.setBackground(row % 2 == 0 ? Ui.CARD : new Color(0x191B30));
                    int modelRow = target.convertRowIndexToModel(row);
                    if (modelRow >= 0 && modelRow < model.rows.size()) {
                        MinecraftProcess process = model.rows.get(modelRow);
                        if (column == 4 && process.supported()) component.setForeground(Ui.OK);
                        else if (column == 4 && process.minecraft()) component.setForeground(Ui.WARN);
                        else component.setForeground(process.minecraft() ? Ui.TEXT : Ui.DEBUG);
                    } else component.setForeground(Ui.TEXT);
                }
                return component;
            }
        });

        table.getSelectionModel().addListSelectionListener(event -> {
            if (event.getValueIsAdjusting()) return;
            int viewRow = table.getSelectedRow();
            int row = viewRow < 0 ? -1 : table.convertRowIndexToModel(viewRow);
            onSelect.accept(row < 0 || row >= model.rows.size() ? null : model.rows.get(row));
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Ui.BORDER));
        scroll.getViewport().setBackground(Ui.CARD);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setBackground(Ui.CARD);
        scroll.getVerticalScrollBar().setForeground(new Color(0x5C4A89));
        add(scroll, BorderLayout.CENTER);
    }

    void setProcesses(List<MinecraftProcess> processes) {
        long previousPid = selectedPid();
        model.rows = new ArrayList<>(processes);
        model.fireTableDataChanged();

        int selection = findPid(previousPid);
        if (selection < 0) {
            for (int i = 0; i < model.rows.size(); i++) {
                if (model.rows.get(i).supported()) { selection = i; break; }
            }
        }
        if (selection < 0) {
            for (int i = 0; i < model.rows.size(); i++) {
                if (model.rows.get(i).minecraft()) { selection = i; break; }
            }
        }

        if (selection >= 0) table.setRowSelectionInterval(selection, selection);
        else table.clearSelection();
    }

    private int findPid(long pid) {
        if (pid < 0) return -1;
        for (int i = 0; i < model.rows.size(); i++) {
            if (model.rows.get(i).pid() == pid) return i;
        }
        return -1;
    }

    private long selectedPid() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) return -1;
        int row = table.convertRowIndexToModel(viewRow);
        return row >= 0 && row < model.rows.size() ? model.rows.get(row).pid() : -1;
    }

    private static final class Model extends AbstractTableModel {
        private static final String[] COLUMNS = { "Process", "PID", "Minecraft Version", "Java", "Status" };
        private List<MinecraftProcess> rows = new ArrayList<>();

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int column) { return COLUMNS[column]; }

        @Override
        public Object getValueAt(int row, int column) {
            MinecraftProcess process = rows.get(row);
            return switch (column) {
                case 0 -> process.processName();
                case 1 -> process.pid();
                case 2 -> process.minecraft() ? process.versionId() : "-";
                case 3 -> process.javaMajor() > 0 ? "Java " + process.javaMajor() : process.javaVersion();
                default -> process.supported() ? "● Supported" : process.minecraft() ? "● Check" : "Other";
            };
        }
    }
}
