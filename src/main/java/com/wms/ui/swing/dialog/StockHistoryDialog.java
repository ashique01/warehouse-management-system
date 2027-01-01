package com.wms.ui.swing.dialog;

import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockTransaction;
import com.wms.model.user.User;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class StockHistoryDialog extends JDialog {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(ZoneId.systemDefault());

    public StockHistoryDialog(
            Window owner,
            List<StockTransaction> transactions,
            List<Product> products,
            List<User> users
    ) {
        super(owner, "Stock Transaction History", ModalityType.APPLICATION_MODAL);

        Map<String, String> productNames = products.stream()
                .collect(Collectors.toMap(
                        Product::getId,
                        Product::getName,
                        (first, ignored) -> first
                ));

        Map<String, String> userNames = users.stream()
                .collect(Collectors.toMap(
                        User::getId,
                        User::getName,
                        (first, ignored) -> first
                ));

        String[] columns = {
                "Transaction ID",
                "Date",
                "Type",
                "Product",
                "Quantity",
                "Performed By",
                "Reference"
        };

        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        transactions.stream()
                .sorted(java.util.Comparator.comparing(
                        StockTransaction::getTimestamp).reversed())
                .forEach(transaction -> model.addRow(new Object[]{
                        transaction.getTransactionId(),
                        DATE_FORMAT.format(transaction.getTimestamp()),
                        transaction.getTransactionType(),
                        productNames.getOrDefault(
                                transaction.getProductId(),
                                transaction.getProductId()),
                        transaction.getQuantity(),
                        userNames.getOrDefault(
                                transaction.getPerformedByUserId(),
                                transaction.getPerformedByUserId()),
                        transaction.getReference()
                }));

        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setRowHeight(27);

        JLabel summary = new JLabel(
                transactions.size() + " transaction(s)"
        );
        summary.setForeground(Theme.TEXT_MUTED);
        summary.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JButton close = new JButton("Close");
        close.addActionListener(event -> dispose());

        JPanel footer = new JPanel(new BorderLayout());
        footer.add(summary, BorderLayout.WEST);
        footer.add(close, BorderLayout.EAST);
        footer.setBorder(BorderFactory.createEmptyBorder(5, 12, 12, 12));

        setLayout(new BorderLayout(0, 8));
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        setSize(1050, 480);
        setLocationRelativeTo(owner);
    }
}