package edu.project.cardgame.ui;

import edu.project.cardgame.card.CardCategory;
import edu.project.cardgame.card.DeckOverview;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/** Application-modal inspection keeps the game thread waiting on the original prompt. */
final class DeckDialog {
    private DeckDialog() { }

    static void show(Window owner, Supplier<DeckOverview> snapshots) {
        if (!SwingUtilities.isEventDispatchThread()) { throw new IllegalStateException("Deck dialog needs the EDT"); }
        JDialog dialog = new JDialog(owner, "Whole deck", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout(8, 10));
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));
        JLabel summary = new JLabel();
        summary.setName("deck-summary");
        JTextArea composition = new JTextArea(3, 60);
        composition.setEditable(false);
        composition.setLineWrap(true);
        composition.setWrapStyleWord(true);
        composition.setOpaque(false);
        JPanel stats = new JPanel(new BorderLayout(0, 6));
        stats.add(summary, BorderLayout.NORTH);
        stats.add(composition, BorderLayout.CENTER);
        panel.add(stats, BorderLayout.NORTH);
        DefaultTableModel model = new DefaultTableModel(new String[]{"Card", "MP", "Type", "Copies", "Effect"}, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable table = new JTable(model);
        table.setName("deck-table");
        table.setRowHeight(27);
        table.getColumnModel().getColumn(4).setPreferredWidth(500);
        table.getColumnModel().getColumn(0).setPreferredWidth(150);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        JComboBox<Object> filter = new JComboBox<>();
        filter.setName("deck-filter");
        filter.addItem("All types");
        for (CardCategory category : CardCategory.values()) { filter.addItem(category); }
        JComboBox<DeckOverview.Sort> sort = new JComboBox<>(DeckOverview.Sort.values());
        sort.setName("deck-sort");
        JLabel shown = new JLabel();
        shown.setName("deck-shown");
        Runnable refresh = () -> {
            DeckOverview overview = snapshots.get();
            summary.setText(overview.summary());
            composition.setText("Whole-deck composition: " + overview.compositionText());
            Object selected = filter.getSelectedItem();
            List<DeckOverview.Entry> rows = overview.entries(selected instanceof CardCategory c ? c : null,
                    (DeckOverview.Sort) sort.getSelectedItem());
            model.setRowCount(0);
            for (DeckOverview.Entry entry : rows) {
                var d = entry.definition();
                model.addRow(new Object[]{d.name(), d.cost(), d.category(), entry.count(), d.description()});
            }
            shown.setText("Shown: " + rows.stream().mapToLong(DeckOverview.Entry::count).sum()
                    + " copies / " + rows.size() + " definitions");
        };
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Type:")); controls.add(filter);
        controls.add(new JLabel("Sort:")); controls.add(sort);
        JButton reset = new JButton("Reset"); reset.setName("deck-reset");
        reset.addActionListener(e -> { filter.setSelectedIndex(0); sort.setSelectedIndex(0); refresh.run(); });
        JButton reload = new JButton("Refresh"); reload.setName("deck-refresh");
        reload.addActionListener(e -> refresh.run());
        JButton close = new JButton("Close deck"); close.setName("deck-close");
        close.addActionListener(e -> dialog.dispose());
        controls.add(reset); controls.add(reload); controls.add(close);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(shown, BorderLayout.NORTH); bottom.add(controls, BorderLayout.SOUTH);
        panel.add(bottom, BorderLayout.SOUTH);
        filter.addActionListener(e -> refresh.run()); sort.addActionListener(e -> refresh.run());
        refresh.run();
        dialog.setContentPane(panel);
        dialog.setSize(980, 490);
        dialog.setMinimumSize(new Dimension(820, 360));
        dialog.setLocationRelativeTo(owner);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setVisible(true);
    }
}
