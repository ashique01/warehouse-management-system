package com.wms.ui.swing.view;

import com.wms.ApplicationContext;
import com.wms.model.points.PointsTransaction;
import com.wms.model.points.PointsTransactionStatus;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.ui.swing.dialog.PointsReviewDialog;
import com.wms.ui.swing.dialog.PointsTransactionDialog;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

public final class PointsPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                    .withZone(ZoneId.systemDefault());

    private final ApplicationContext context;
    private final Supplier<User> operatorSupplier;
    private final StatusMessage statusMessage = new StatusMessage();
    private final Runnable onDataChanged;

    private final JTextField searchField = new JTextField(16);

    private final JComboBox<String> statusFilter =
            new JComboBox<>(new String[]{
                    "All Statuses",
                    "PENDING_APPROVAL",
                    "APPROVED",
                    "REJECTED"
            });

    private final JLabel totalLabel = new JLabel("0");
    private final JLabel pendingLabel = new JLabel("0");
    private final JLabel approvedLabel = new JLabel("0");
    private final JLabel balanceLabel = new JLabel("0");

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new Object[]{
                            "Transaction ID",
                            "Employee",
                            "Employee ID",
                            "Type",
                            "Points",
                            "Reason",
                            "Status",
                            "Created By",
                            "Created At",
                            "Reviewed By",
                            "Review Comment"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    private final JButton rewardButton = new JButton("Create Reward");
    private final JButton penaltyButton = new JButton("Create Penalty");
    private final JButton reviewButton = new JButton("Review Selected");

    public PointsPanel(
            ApplicationContext context,
            Supplier<User> operatorSupplier,
            Runnable onDataChanged
    ) {
        this.context = context;
        this.operatorSupplier = operatorSupplier;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BACKGROUND);
        setBorder(new EmptyBorder(22, 24, 20, 24));

        add(createHeader(), BorderLayout.NORTH);
        add(createTableArea(), BorderLayout.CENTER);
        add(statusMessage.wrap(createActionBar()), BorderLayout.SOUTH);

        configureTable();
        configureActions();
        refreshData();
    }

    private User operator() {
        return operatorSupplier.get();
    }

    private boolean isManager() {
        return operator() instanceof WarehouseManager
                && operator().isActive();
    }

    private boolean isStaff() {
        return operator() instanceof WarehouseStaff;
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(0, 15));
        header.setOpaque(false);

        JPanel titleArea = new JPanel();
        titleArea.setOpaque(false);
        titleArea.setLayout(new BoxLayout(titleArea, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Points & Rewards");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Manage staff rewards, penalties and points approval history."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        titleArea.add(title);
        titleArea.add(Box.createVerticalStrut(5));
        titleArea.add(subtitle);

        JPanel metrics = new JPanel(new GridLayout(1, 4, 10, 0));
        metrics.setOpaque(false);

        metrics.add(metricCard("Total Transactions", totalLabel));
        metrics.add(metricCard("Pending Approval", pendingLabel));
        metrics.add(metricCard("Approved", approvedLabel));
        metrics.add(metricCard("My / Staff Balance", balanceLabel));

        header.add(titleArea, BorderLayout.NORTH);
        header.add(metrics, BorderLayout.CENTER);

        return header;
    }

    private JPanel metricCard(String heading, JLabel value) {
        JPanel card = new JPanel(new BorderLayout(0, 7));
        card.setBackground(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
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

        JPanel toolbar = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 8, 4)
        );
        toolbar.setOpaque(false);

        JLabel searchLabel = new JLabel("Search");
        searchLabel.setForeground(Theme.TEXT);

        JButton applyButton = new JButton("Apply Filters");
        JButton refreshButton = new JButton("Refresh");

        statusFilter.setPreferredSize(new Dimension(180, 30));

        applyButton.addActionListener(event -> refreshData());
        refreshButton.addActionListener(event -> {
            searchField.setText("");
            statusFilter.setSelectedIndex(0);
            refreshData();
        });

        toolbar.add(searchLabel);
        toolbar.add(searchField);
        toolbar.add(new JLabel("Status"));
        toolbar.add(statusFilter);
        toolbar.add(applyButton);
        toolbar.add(refreshButton);

        configureTable();

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.getViewport().setBackground(Theme.SURFACE);

        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private void configureTable() {
        table.setRowHeight(32);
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

        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] widths = {
                230, 150, 105, 85, 65, 220,
                145, 130, 145, 130, 220
        };

        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i)
                    .setPreferredWidth(widths[i]);
        }
    }

    private JPanel createActionBar() {
        JPanel bar = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 9, 5)
        );
        bar.setOpaque(false);

        rewardButton.setBackground(Theme.SUCCESS);
        rewardButton.setForeground(Color.WHITE);
        penaltyButton.setBackground(Theme.DANGER);
        penaltyButton.setForeground(Color.WHITE);
        reviewButton.setBackground(Theme.PRIMARY);
        reviewButton.setForeground(Color.WHITE);

        for (JButton button : List.of(
                rewardButton, penaltyButton, reviewButton)) {
            button.setFont(Theme.FONT_MEDIUM);
            button.setFocusPainted(false);
            button.setCursor(Cursor.getPredefinedCursor(
                    Cursor.HAND_CURSOR));
        }

        bar.add(rewardButton);
        bar.add(penaltyButton);
        bar.add(reviewButton);

        return bar;
    }

    private void configureActions() {
        rewardButton.addActionListener(event -> createTransaction("REWARD"));
        penaltyButton.addActionListener(event -> createTransaction("PENALTY"));
        reviewButton.addActionListener(event -> reviewSelected());

        searchField.addActionListener(event -> refreshData());
    }

    public void refreshData() {
        User current = operator();

        if (current == null) {
            return;
        }

        List<PointsTransaction> allTransactions =
                context.getPointsService().getAllTransactions();

        List<PointsTransaction> visibleTransactions;

        if (isStaff()) {
            visibleTransactions = context.getPointsService()
                    .getEmployeeTransactions(current.getId());
        } else if (current instanceof Admin
                || current instanceof WarehouseManager) {
            visibleTransactions = allTransactions;
        } else {
            visibleTransactions = List.of();
        }

        int pending = (int) visibleTransactions.stream()
                .filter(transaction ->
                        transaction.getStatus()
                                == PointsTransactionStatus.PENDING_APPROVAL)
                .count();

        int approved = (int) visibleTransactions.stream()
                .filter(transaction ->
                        transaction.getStatus()
                                == PointsTransactionStatus.APPROVED)
                .count();

        totalLabel.setText(String.valueOf(visibleTransactions.size()));
        pendingLabel.setText(String.valueOf(pending));
        approvedLabel.setText(String.valueOf(approved));

        if (isStaff()) {
            balanceLabel.setText(String.valueOf(
                    context.getPointsService()
                            .getEmployeeBalance(current.getId())));
        } else {
            balanceLabel.setText("—");
        }

        boolean manager = isManager();

        rewardButton.setVisible(manager);
        penaltyButton.setVisible(manager);
        reviewButton.setVisible(manager);

        populateTable(visibleTransactions);
    }

    private void populateTable(List<PointsTransaction> transactions) {
        tableModel.setRowCount(0);

        String query = searchField.getText().trim()
                .toLowerCase(Locale.ROOT);

        String selectedStatus =
                (String) statusFilter.getSelectedItem();

        for (PointsTransaction transaction : transactions) {
            User employee = findUser(transaction.getEmployeeId());
            User creator = findUser(transaction.getCreatedByUserId());
            User reviewer = transaction.getReviewedByUserId() == null
                    ? null
                    : findUser(transaction.getReviewedByUserId());

            String employeeName = employee == null
                    ? transaction.getEmployeeId()
                    : employee.getName();

            String creatorName = creator == null
                    ? transaction.getCreatedByUserId()
                    : creator.getName();

            String reviewerName = reviewer == null
                    ? transaction.getReviewedByUserId() == null
                    ? "—"
                    : transaction.getReviewedByUserId()
                    : reviewer.getName();

            if (selectedStatus != null
                    && !selectedStatus.equals("All Statuses")
                    && !transaction.getStatus().name().equals(selectedStatus)) {
                continue;
            }

            String searchable = String.join(" ",
                    transaction.getTransactionId(),
                    transaction.getEmployeeId(),
                    employeeName,
                    transaction.getType(),
                    transaction.getReason(),
                    transaction.getStatus().name(),
                    creatorName
            ).toLowerCase(Locale.ROOT);

            if (!query.isEmpty() && !searchable.contains(query)) {
                continue;
            }

            tableModel.addRow(new Object[]{
                    transaction.getTransactionId(),
                    employeeName,
                    transaction.getEmployeeId(),
                    transaction.getType(),
                    transaction.getPoints(),
                    transaction.getReason(),
                    transaction.getStatus(),
                    creatorName,
                    DATE_FORMAT.format(transaction.getCreatedAt()),
                    reviewerName,
                    transaction.getReviewComment().isBlank()
                            ? "—"
                            : transaction.getReviewComment()
            });
        }
    }

    private User findUser(String userId) {
        if (userId == null) {
            return null;
        }

        try {
            return context.getUserService().findById(userId);
        } catch (NoSuchElementException exception) {
            return null;
        }
    }

    private PointsTransaction selectedTransaction() {
        int selectedRow = table.getSelectedRow();

        if (selectedRow < 0) {
            return null;
        }

        int modelRow = table.convertRowIndexToModel(selectedRow);
        String transactionId =
                String.valueOf(tableModel.getValueAt(modelRow, 0));

        return context.getPointsService().findTransaction(transactionId);
    }

    private void createTransaction(String type) {
        if (!isManager()) {
            return;
        }

        PointsTransactionDialog.TransactionInput input =
                PointsTransactionDialog.showDialog(
                        SwingUtilities.getWindowAncestor(this),
                        context.getUserService().getAllUsers(),
                        type
                );

        if (input == null) {
            return;
        }

        try {
            PointsTransaction transaction;

            if ("REWARD".equals(type)) {
                transaction = context.getPointsService().createReward(
                        input.employeeId(),
                        input.points(),
                        input.reason(),
                        operator().getId()
                );
            } else {
                transaction = context.getPointsService().createPenalty(
                        input.employeeId(),
                        input.points(),
                        input.reason(),
                        operator().getId()
                );
            }

            refreshData();

            statusMessage.showSuccess(
                    type + " proposal created. Pending manager approval. "
                            + "Transaction ID: " + transaction.getTransactionId()
            );

            onDataChanged.run();

        } catch (IllegalArgumentException | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private void reviewSelected() {
        if (!isManager()) {
            return;
        }

        PointsTransaction transaction = selectedTransaction();

        if (transaction == null) {
            showError("Select a transaction first.");
            return;
        }

        if (transaction.getStatus()
                != PointsTransactionStatus.PENDING_APPROVAL) {
            showError("Only pending transactions can be reviewed.");
            return;
        }

        PointsReviewDialog.ReviewInput input =
                PointsReviewDialog.showDialog(
                        SwingUtilities.getWindowAncestor(this),
                        transaction
                );

        if (input == null) {
            return;
        }

        try {
            PointsTransaction reviewed;

            if (input.approved()) {
                reviewed = context.getPointsService().approveTransaction(
                        transaction.getTransactionId(),
                        operator().getId(),
                        input.comment()
                );
            } else {
                reviewed = context.getPointsService().rejectTransaction(
                        transaction.getTransactionId(),
                        operator().getId(),
                        input.comment()
                );
            }

            refreshData();

            String message = input.approved()
                    ? "Transaction approved."
                    : "Transaction rejected.";

            if (input.approved()) {
                int balance = context.getPointsService()
                        .getEmployeeBalance(reviewed.getEmployeeId());

                message += " · Updated employee balance: " + balance;
            }

            statusMessage.showSuccess(message);
            onDataChanged.run();

        } catch (IllegalArgumentException
                 | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "Points Management",
                JOptionPane.WARNING_MESSAGE
        );
    }
}
