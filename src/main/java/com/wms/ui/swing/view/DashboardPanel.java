package com.wms.ui.swing.view;

import com.wms.ApplicationContext;
import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockTransaction;
import com.wms.model.user.User;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

public final class DashboardPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
                    .withZone(ZoneId.systemDefault());

    private final ApplicationContext context;

    private final JLabel usersValue = createMetricValue();
    private final JLabel productsValue = createMetricValue();
    private final JLabel transactionsValue = createMetricValue();
    private final JLabel attendanceValue = createMetricValue();
    private final JLabel evaluationsValue = createMetricValue();
    private final JLabel pointsValue = createMetricValue();
    private final JLabel lowStockValue = createMetricValue();

    private final DefaultTableModel lowStockModel =
            createTableModel("Product", "Category", "Quantity", "Reorder Level");

    private final DefaultTableModel activityModel =
            createTableModel(
                    "Date",
                    "Transaction",
                    "Product",
                    "Quantity",
                    "Performed By"
            );

    private final JTable lowStockTable = createTable(lowStockModel);
    private final JTable activityTable = createTable(activityModel);

    private final JLabel lastUpdatedLabel =
            new JLabel("Last updated: --");

    public DashboardPanel(ApplicationContext context) {
        this.context = context;

        setLayout(new BorderLayout(20, 20));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(25, 30, 25, 30));

        add(createHeader(), BorderLayout.NORTH);
        add(createDashboardContent(), BorderLayout.CENTER);

        refreshMetrics();
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(15, 10));
        header.setOpaque(false);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Dashboard");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Monitor warehouse operations and business activity"
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        titles.add(title);
        titles.add(Box.createVerticalStrut(7));
        titles.add(subtitle);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));

        JButton refreshButton = new JButton("Refresh Dashboard");
        refreshButton.setFont(Theme.FONT_MEDIUM);
        refreshButton.setForeground(Color.WHITE);
        refreshButton.setBackground(Theme.PRIMARY);
        refreshButton.setFocusPainted(false);
        refreshButton.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );
        refreshButton.setAlignmentX(Component.RIGHT_ALIGNMENT);
        refreshButton.addActionListener(event -> refreshMetrics());

        lastUpdatedLabel.setFont(Theme.FONT);
        lastUpdatedLabel.setForeground(Theme.TEXT_MUTED);
        lastUpdatedLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);

        actions.add(refreshButton);
        actions.add(Box.createVerticalStrut(8));
        actions.add(lastUpdatedLabel);

        header.add(titles, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        return header;
    }

    private JScrollPane createDashboardContent() {
        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        content.add(createSectionHeading(
                "Operational Overview",
                "A summary of the current warehouse records"
        ));
        content.add(Box.createVerticalStrut(14));
        content.add(createMetrics());
        content.add(Box.createVerticalStrut(28));

        content.add(createSectionHeading(
                "Warehouse Activity",
                "Recent stock movements and products requiring attention"
        ));
        content.add(Box.createVerticalStrut(14));
        content.add(createActivitySections());

        JScrollPane scrollPane = new JScrollPane(content);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(18);

        return scrollPane;
    }

    private JPanel createSectionHeading(
            String titleText,
            String subtitleText
    ) {
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel(titleText);
        title.setFont(Theme.FONT_HEADING);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(subtitleText);
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        heading.add(title);
        heading.add(Box.createVerticalStrut(5));
        heading.add(subtitle);

        return heading;
    }

    private JPanel createMetrics() {
        JPanel grid = new JPanel(new GridLayout(0, 3, 16, 16));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);

        grid.add(createMetricCard("Total Users", usersValue, Theme.PRIMARY));
        grid.add(createMetricCard("Products", productsValue, Theme.PRIMARY));
        grid.add(createMetricCard(
                "Stock Transactions", transactionsValue, Theme.PRIMARY
        ));
        grid.add(createMetricCard(
                "Attendance Records", attendanceValue, Theme.PRIMARY
        ));
        grid.add(createMetricCard(
                "Evaluations", evaluationsValue, Theme.PRIMARY
        ));
        grid.add(createMetricCard(
                "Points Transactions", pointsValue, Theme.PRIMARY
        ));
        grid.add(createMetricCard(
                "Low-stock Products", lowStockValue, Theme.WARNING
        ));

        return grid;
    }

    private JPanel createMetricCard(
            String title,
            JLabel value,
            Color accent
    ) {
        JPanel card = new JPanel(new BorderLayout(10, 15));
        card.setBackground(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(
                        0, 3, 0, 0, accent
                ),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.BORDER),
                        BorderFactory.createEmptyBorder(18, 17, 18, 17)
                )
        ));

        JLabel heading = new JLabel(title);
        heading.setForeground(Theme.TEXT_MUTED);
        heading.setFont(Theme.FONT_MEDIUM);

        card.add(heading, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);

        return card;
    }

    private JPanel createActivitySections() {
        JPanel sections = new JPanel(new GridLayout(1, 2, 18, 0));
        sections.setOpaque(false);
        sections.setAlignmentX(Component.LEFT_ALIGNMENT);

        sections.add(createSectionPanel(
                "Low-stock Alerts",
                "Active products at or below their reorder level",
                lowStockTable
        ));

        sections.add(createSectionPanel(
                "Recent Stock Activity",
                "Latest five stock receipts and issues",
                activityTable
        ));

        return sections;
    }

    private JPanel createSectionPanel(
            String titleText,
            String description,
            JTable table
    ) {
        JPanel panel = new JPanel(new BorderLayout(10, 12));
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)
        ));

        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));

        JLabel title = new JLabel(titleText);
        title.setFont(Theme.FONT_MEDIUM);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(description);
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        heading.add(title);
        heading.add(Box.createVerticalStrut(5));
        heading.add(subtitle);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scrollPane.getViewport().setBackground(Theme.SURFACE);
        scrollPane.setPreferredSize(new Dimension(400, 210));

        panel.add(heading, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private DefaultTableModel createTableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JTable createTable(DefaultTableModel model) {
        JTable table = new JTable(model);

        table.setFont(Theme.FONT);
        table.setForeground(Theme.TEXT);
        table.setBackground(Theme.SURFACE);
        table.setSelectionBackground(Theme.SURFACE_LIGHT);
        table.setSelectionForeground(Theme.TEXT);
        table.setGridColor(Theme.BORDER);
        table.setRowHeight(30);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(Theme.FONT_MEDIUM);
        header.setForeground(Theme.TEXT);
        header.setBackground(Theme.SURFACE_LIGHT);
        header.setReorderingAllowed(false);

        return table;
    }

    private JLabel createMetricValue() {
        JLabel label = new JLabel("0");
        label.setForeground(Theme.PRIMARY);
        label.setFont(Theme.FONT_METRIC);
        return label;
    }

    public void refreshMetrics() {
        usersValue.setText(String.valueOf(
                context.getUserService().getUserCount()
        ));

        productsValue.setText(String.valueOf(
                context.getInventoryService().getProductCount()
        ));

        transactionsValue.setText(String.valueOf(
                context.getInventoryService().getTransactionCount()
        ));

        attendanceValue.setText(String.valueOf(
                context.getAttendanceService().getRecordCount()
        ));

        evaluationsValue.setText(String.valueOf(
                context.getEvaluationService().getEvaluationCount()
        ));

        pointsValue.setText(String.valueOf(
                context.getPointsService().getTransactionCount()
        ));

        refreshLowStockProducts();
        refreshRecentActivity();

        lastUpdatedLabel.setText(
                "Last updated: "
                        + DATE_FORMAT.format(java.time.Instant.now())
        );
    }

    private void refreshLowStockProducts() {
        lowStockModel.setRowCount(0);

        List<Product> lowStockProducts =
                context.getInventoryService()
                        .getAllProducts()
                        .stream()
                        .filter(Product::isActive)
                        .filter(Product::isLowStock)
                        .sorted(Comparator.comparingInt(Product::getQuantity))
                        .toList();

        lowStockValue.setText(String.valueOf(lowStockProducts.size()));

        for (Product product : lowStockProducts.stream().limit(10).toList()) {
            lowStockModel.addRow(new Object[]{
                    product.getName(),
                    product.getCategory(),
                    product.getQuantity(),
                    product.getReorderLevel()
            });
        }

        if (lowStockProducts.isEmpty()) {
            lowStockModel.addRow(new Object[]{
                    "No low-stock products",
                    "-",
                    "-",
                    "-"
            });
        }
    }

    private void refreshRecentActivity() {
        activityModel.setRowCount(0);

        List<StockTransaction> recentTransactions =
                context.getInventoryService()
                        .getAllTransactions()
                        .stream()
                        .sorted(
                                Comparator.comparing(
                                        StockTransaction::getTimestamp
                                ).reversed()
                        )
                        .limit(5)
                        .toList();

        for (StockTransaction transaction : recentTransactions) {
            activityModel.addRow(new Object[]{
                    DATE_FORMAT.format(transaction.getTimestamp()),
                    transaction.getTransactionType(),
                    resolveProductName(transaction.getProductId()),
                    transaction.getQuantity(),
                    resolveUserName(transaction.getPerformedByUserId())
            });
        }

        if (recentTransactions.isEmpty()) {
            activityModel.addRow(new Object[]{
                    "No stock activity",
                    "-",
                    "-",
                    "-",
                    "-"
            });
        }
    }

    private String resolveProductName(String productId) {
        Product product = context.getInventoryService()
                .findProductById(productId);

        return product != null ? product.getName() : productId;
    }

    private String resolveUserName(String userId) {
        try {
            User user = context.getUserService().findById(userId);
            return user.getName();
        } catch (NoSuchElementException exception) {
            return userId;
        }
    }
}
