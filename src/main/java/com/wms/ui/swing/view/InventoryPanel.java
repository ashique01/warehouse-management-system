package com.wms.ui.swing.view;

import com.wms.ApplicationContext;
import com.wms.model.inventory.Product;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.persistence.PersistenceCoordinator;
import com.wms.ui.swing.dialog.ProductDialog;
import com.wms.ui.swing.dialog.StockHistoryDialog;
import com.wms.ui.swing.dialog.StockTransactionDialog;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

public final class InventoryPanel extends JPanel {

    private final ApplicationContext context;
    private final Supplier<User> operatorSupplier;
    private final Runnable onDataChanged;
private final StatusMessage statusMessage = new StatusMessage();

    private final JTextField searchField = new JTextField(20);
    private final JComboBox<String> filterCombo =
            new JComboBox<>(new String[]{
                    "All Products", "Active", "Inactive", "Low Stock"
            });

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{
                            "Product ID", "Product Name", "Category",
                            "Unit Price", "Quantity", "Reorder Level",
                            "Stock Status", "Active"
                    },
                    0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    private final JLabel totalLabel = new JLabel("0");
    private final JLabel activeLabel = new JLabel("0");
    private final JLabel lowStockLabel = new JLabel("0");
    private final JLabel transactionLabel = new JLabel("0");

    private final JButton addButton = new JButton("Add Product");
    private final JButton editButton = new JButton("Edit");
    private final JButton statusButton = new JButton("Activate / Deactivate");
    private final JButton deleteButton = new JButton("Delete");
    private final JButton receiveButton = new JButton("Receive Stock");
    private final JButton issueButton = new JButton("Issue Stock");
    private final JButton historyButton = new JButton("Transaction History");

    public InventoryPanel(
            ApplicationContext context,
            Supplier<User> operatorSupplier,
            Runnable onDataChanged
    ) {
        this.context = context;
        this.operatorSupplier = operatorSupplier;

        this.onDataChanged = onDataChanged;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(22, 24, 20, 24));

        add(createHeader(), BorderLayout.NORTH);
        add(createTableArea(), BorderLayout.CENTER);
        add(statusMessage.wrap(createActionBar()), BorderLayout.SOUTH);

        configureTable();
        configureActions();
        configureSearch();

        refreshData();
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(0, 16));
        header.setOpaque(false);

        JPanel titleArea = new JPanel();
        titleArea.setLayout(new BoxLayout(titleArea, BoxLayout.Y_AXIS));
        titleArea.setOpaque(false);

        JLabel title = new JLabel("Inventory Management");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Manage products, stock levels and warehouse movements."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        titleArea.add(title);
        titleArea.add(Box.createVerticalStrut(5));
        titleArea.add(subtitle);

        JPanel metrics = new JPanel(new GridLayout(1, 4, 10, 0));
        metrics.setOpaque(false);

        metrics.add(metricCard("Total Products", totalLabel));
        metrics.add(metricCard("Active Products", activeLabel));
        metrics.add(metricCard("Low Stock", lowStockLabel));
        metrics.add(metricCard("Transactions", transactionLabel));

        header.add(titleArea, BorderLayout.NORTH);
        header.add(metrics, BorderLayout.CENTER);

        return header;
    }

    private JPanel metricCard(String heading, JLabel value) {
        JPanel card = new JPanel(new BorderLayout(0, 7));
        card.setBackground(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 15, 12, 15)
        ));

        JLabel label = new JLabel(heading);
        label.setFont(Theme.FONT);
        label.setForeground(Theme.TEXT_MUTED);

        value.setFont(Theme.FONT_METRIC);
        value.setForeground(Theme.PRIMARY);

        card.add(label, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);

        return card;
    }

    private JPanel createTableArea() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        toolbar.setOpaque(false);

        JLabel searchLabel = new JLabel("Search");
        searchLabel.setForeground(Theme.TEXT);

        searchField.setToolTipText("Search by product ID, name or category");

        filterCombo.setPreferredSize(new Dimension(150, 30));

        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(event -> refreshData());

        toolbar.add(searchLabel);
        toolbar.add(searchField);
        toolbar.add(filterCombo);
        toolbar.add(refreshButton);

        table.setRowHeight(30);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setGridColor(Theme.BORDER);
        table.setBackground(Theme.SURFACE);
        table.setForeground(Theme.TEXT);
        table.setSelectionBackground(Theme.PRIMARY_HOVER);
        table.setSelectionForeground(Color.WHITE);
        table.setFont(Theme.FONT);

        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setBackground(Theme.SURFACE_LIGHT);
        table.getTableHeader().setForeground(Theme.TEXT);
        table.getTableHeader().setFont(Theme.FONT_MEDIUM);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.getViewport().setBackground(Theme.SURFACE);
        scrollPane.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createActionBar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        panel.setOpaque(false);

        stylePrimary(addButton);
        styleButton(editButton);
        styleButton(statusButton);
        styleButton(deleteButton);
        styleButton(receiveButton);
        styleButton(issueButton);
        styleButton(historyButton);

        panel.add(addButton);
        panel.add(editButton);
        panel.add(statusButton);
        panel.add(deleteButton);
        panel.add(receiveButton);
        panel.add(issueButton);
        panel.add(historyButton);

        return panel;
    }

    private void stylePrimary(JButton button) {
        button.setBackground(Theme.PRIMARY);
        button.setForeground(Color.WHITE);
        button.setFont(Theme.FONT_MEDIUM);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void styleButton(JButton button) {
        button.setBackground(Theme.SURFACE_LIGHT);
        button.setForeground(Theme.TEXT);
        button.setFont(Theme.FONT);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void configureTable() {
        table.getColumnModel().getColumn(0).setPreferredWidth(100);
        table.getColumnModel().getColumn(1).setPreferredWidth(180);
        table.getColumnModel().getColumn(2).setPreferredWidth(130);
        table.getColumnModel().getColumn(6).setPreferredWidth(110);
    }

    private void configureActions() {
        addButton.addActionListener(event -> addProduct());
        editButton.addActionListener(event -> editProduct());
        statusButton.addActionListener(event -> toggleProductStatus());
        deleteButton.addActionListener(event -> deleteProduct());
        receiveButton.addActionListener(event -> receiveStock());
        issueButton.addActionListener(event -> issueStock());
        historyButton.addActionListener(event -> showHistory());

        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateActionAvailability();
            }
        });

        updateActionAvailability();
    }

    private void configureSearch() {
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                refreshTable();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                refreshTable();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                refreshTable();
            }
        });

        filterCombo.addActionListener(event -> refreshTable());
    }

    public void refreshData() {
        List<Product> products = context.getInventoryService().getAllProducts();

        long activeCount = products.stream()
                .filter(Product::isActive)
                .count();

        long lowStockCount = products.stream()
                .filter(Product::isActive)
                .filter(Product::isLowStock)
                .count();

        totalLabel.setText(String.valueOf(products.size()));
        activeLabel.setText(String.valueOf(activeCount));
        lowStockLabel.setText(String.valueOf(lowStockCount));
        transactionLabel.setText(
                String.valueOf(context.getInventoryService().getTransactionCount())
        );

        refreshTable();
    }

    private void refreshTable() {
        String query = searchField.getText().trim().toLowerCase();
        String filter = (String) filterCombo.getSelectedItem();

        List<Product> products = context.getInventoryService()
                .getAllProducts()
                .stream()
                .filter(product ->
                        product.getId().toLowerCase().contains(query)
                                || product.getName().toLowerCase().contains(query)
                                || product.getCategory().toLowerCase().contains(query))
                .filter(product -> switch (filter == null ? "All Products" : filter) {
                    case "Active" -> product.isActive();
                    case "Inactive" -> !product.isActive();
                    case "Low Stock" -> product.isActive() && product.isLowStock();
                    default -> true;
                })
                .sorted(Comparator.comparing(Product::getName))
                .toList();

        tableModel.setRowCount(0);

        for (Product product : products) {
            tableModel.addRow(new Object[]{
                    product.getId(),
                    product.getName(),
                    product.getCategory(),
                    product.getUnitPrice().toPlainString(),
                    product.getQuantity(),
                    product.getReorderLevel(),
                    product.isActive() && product.isLowStock()
                            ? "LOW STOCK"
                            : "NORMAL",
                    product.isActive() ? "Active" : "Inactive"
            });
        }

        updateActionAvailability();
    }

    private Product getSelectedProduct() {
        int selectedRow = table.getSelectedRow();

        if (selectedRow < 0) {
            return null;
        }

        int modelRow = table.convertRowIndexToModel(selectedRow);
        String productId = String.valueOf(tableModel.getValueAt(modelRow, 0));

        return context.getInventoryService().findProductById(productId);
    }

    private boolean isManagerOrAdmin() {
        User operator = operatorSupplier.get();

        return operator instanceof Admin
                || operator instanceof WarehouseManager;
    }

    private void updateActionAvailability() {
        Product selected = getSelectedProduct();
        boolean hasSelection = selected != null;
        boolean manager = isManagerOrAdmin();

        addButton.setEnabled(manager);
        editButton.setEnabled(manager && hasSelection);
        statusButton.setEnabled(manager && hasSelection);
        deleteButton.setEnabled(manager && hasSelection);
        receiveButton.setEnabled(manager && hasSelection && selected.isActive());
        issueButton.setEnabled(hasSelection && selected.isActive());
    }

    private void addProduct() {
        if (!isManagerOrAdmin()) {
            return;
        }

        Product product = ProductDialog.showDialog(
                SwingUtilities.getWindowAncestor(this),
                null
        );

        if (product == null) {
            return;
        }

        try {
            context.getInventoryService().addProduct(product);
            refreshData();
            onDataChanged.run();
            showSuccess("Product added successfully.");
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void editProduct() {
        if (!isManagerOrAdmin()) {
            return;
        }

        Product existing = getSelectedProduct();

        if (existing == null) {
            showSelectProductMessage();
            return;
        }

        Product updated = ProductDialog.showDialog(
                SwingUtilities.getWindowAncestor(this),
                existing
        );

        if (updated == null) {
            return;
        }

        try {
            context.getInventoryService().updateProduct(
                    existing.getId(),
                    updated.getName(),
                    updated.getCategory(),
                    updated.getUnitPrice(),
                    updated.getReorderLevel()
            );

            refreshData();
            onDataChanged.run();
            showSuccess("Product details updated.");
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void toggleProductStatus() {
        if (!isManagerOrAdmin()) {
            return;
        }

        Product product = getSelectedProduct();

        if (product == null) {
            showSelectProductMessage();
            return;
        }

        boolean newStatus = !product.isActive();

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to "
                        + (newStatus ? "activate " : "deactivate ")
                        + product.getName() + "?",
                "Confirm Status Change",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            context.getInventoryService().updateProductStatus(
                    product.getId(), newStatus
            );

            refreshData();
            onDataChanged.run();
            showSuccess("Product status updated.");
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void deleteProduct() {
        if (!isManagerOrAdmin()) {
            return;
        }

        Product product = getSelectedProduct();

        if (product == null) {
            showSelectProductMessage();
            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Delete product " + product.getName() + "?\n"
                        + "Products with stock or transaction history cannot be deleted.",
                "Confirm Product Deletion",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            boolean deleted = context.getInventoryService()
                    .deleteProduct(product.getId());

            refreshData();

            if (deleted) {
                onDataChanged.run();
                showSuccess("Product deleted.");
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "This product cannot be deleted because it has stock "
                                + "or transaction history.\n"
                                + "You can deactivate it instead.",
                        "Product Cannot Be Deleted",
                        JOptionPane.WARNING_MESSAGE
                );
            }
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void receiveStock() {
        if (!isManagerOrAdmin()) {
            return;
        }

        Product selected = getSelectedProduct();

        if (selected == null || !selected.isActive()) {
            showSelectProductMessage();
            return;
        }

        StockTransactionDialog.TransactionInput input =
                StockTransactionDialog.showDialog(
                        SwingUtilities.getWindowAncestor(this),
                        context.getInventoryService().getAllProducts(),
                        "Receive"
                );

        if (input == null) {
            return;
        }

        try {
            context.getInventoryService().receiveStock(
                    input.productId(),
                    input.quantity(),
                    operatorSupplier.get().getId(),
                    input.reference()
            );

            refreshData();
            onDataChanged.run();
            showSuccess("Stock received successfully.");
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void issueStock() {
        Product selected = getSelectedProduct();

        if (selected == null || !selected.isActive()) {
            showSelectProductMessage();
            return;
        }

        StockTransactionDialog.TransactionInput input =
                StockTransactionDialog.showDialog(
                        SwingUtilities.getWindowAncestor(this),
                        context.getInventoryService().getAllProducts(),
                        "Issue"
                );

        if (input == null) {
            return;
        }

        try {
            context.getInventoryService().issueStock(
                    input.productId(),
                    input.quantity(),
                    operatorSupplier.get().getId(),
                    input.reference()
            );

            refreshData();
            onDataChanged.run();
            showSuccess("Stock issued successfully.");
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void showHistory() {
        new StockHistoryDialog(
                SwingUtilities.getWindowAncestor(this),
                context.getInventoryService().getAllTransactions(),
                context.getInventoryService().getAllProducts(),
                context.getUserService().getAllUsers()
        ).setVisible(true);
    }

    private void showSelectProductMessage() {
        JOptionPane.showMessageDialog(
                this,
                "Select a product from the table first.",
                "No Product Selected",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    private void showSuccess(String message) {
        statusMessage.showSuccess(
                message + " Remember to use Save Data to persist your changes."
        );
    }

    private void showError(Throwable exception) {
        JOptionPane.showMessageDialog(
                this,
                exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage(),
                "Inventory Operation Failed",
                JOptionPane.ERROR_MESSAGE
        );
    }
}