package com.wms.ui.swing.view;

import com.wms.ApplicationContext;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.ui.swing.dialog.UserDialog;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

public final class UserManagementPanel extends JPanel {

    private final ApplicationContext context;
    private final Supplier<User> operatorSupplier;
    private final StatusMessage statusMessage = new StatusMessage();
    private final Runnable onDataChanged;

    private final JTextField searchField = new JTextField(22);
    private final JComboBox<String> roleFilter =
            new JComboBox<>(new String[]{
                    "All Roles", "ADMIN", "MANAGER", "STAFF"
            });
    private final JComboBox<String> statusFilter =
            new JComboBox<>(new String[]{
                    "All Statuses", "Active", "Inactive"
            });

    private final JLabel totalLabel = new JLabel();
    private final JLabel activeLabel = new JLabel();
    private final JLabel inactiveLabel = new JLabel();

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new Object[]{
                            "User ID", "Full Name", "Email",
                            "Role", "Status"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    private final JButton editButton = new JButton("Edit User");
    private final JButton statusButton =
            new JButton("Activate / Deactivate");
    private final JButton deleteButton = new JButton("Delete User");

    public UserManagementPanel(
            ApplicationContext context,
            Supplier<User> operatorSupplier,
            Runnable onDataChanged
    ) {
        this.context = context;
        this.operatorSupplier = operatorSupplier;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(15, 15));
        setBackground(Theme.BACKGROUND);
        setBorder(new EmptyBorder(22, 25, 22, 25));

        buildInterface();
        refreshData();
    }

    private void buildInterface() {
        add(createHeader(), BorderLayout.NORTH);
        add(createTablePanel(), BorderLayout.CENTER);
        add(statusMessage.wrap(createFooter()), BorderLayout.SOUTH);

        searchField.getDocument().addDocumentListener(
                new javax.swing.event.DocumentListener() {
                    @Override
                    public void insertUpdate(
                            javax.swing.event.DocumentEvent event) {
                        refreshTable();
                    }

                    @Override
                    public void removeUpdate(
                            javax.swing.event.DocumentEvent event) {
                        refreshTable();
                    }

                    @Override
                    public void changedUpdate(
                            javax.swing.event.DocumentEvent event) {
                        refreshTable();
                    }
                }
        );

        roleFilter.addActionListener(event -> refreshTable());
        statusFilter.addActionListener(event -> refreshTable());

        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateActionAvailability();
            }
        });

        editButton.addActionListener(event -> editSelectedUser());
        statusButton.addActionListener(event -> toggleSelectedStatus());
        deleteButton.addActionListener(event -> deleteSelectedUser());
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(10, 15));
        header.setOpaque(false);

        JPanel titlePanel = new JPanel();
        titlePanel.setLayout(new BoxLayout(titlePanel, BoxLayout.Y_AXIS));
        titlePanel.setOpaque(false);

        JLabel title = new JLabel("User Management");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Manage administrator, manager and warehouse staff accounts."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        titlePanel.add(title);
        titlePanel.add(Box.createVerticalStrut(5));
        titlePanel.add(subtitle);

        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(event -> refreshData());

        header.add(titlePanel, BorderLayout.WEST);
        header.add(refreshButton, BorderLayout.EAST);

        JPanel lower = new JPanel(new BorderLayout(10, 10));
        lower.setOpaque(false);
        lower.setBorder(new EmptyBorder(18, 0, 0, 0));

        JPanel metrics = new JPanel(new GridLayout(1, 3, 12, 0));
        metrics.setOpaque(false);
        metrics.add(createMetricCard("Total Users", totalLabel));
        metrics.add(createMetricCard("Active Users", activeLabel));
        metrics.add(createMetricCard("Inactive Users", inactiveLabel));

        JPanel filters = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 10, 8)
        );
        filters.setOpaque(false);

        searchField.setToolTipText("Search ID, name or email");
        roleFilter.setPreferredSize(new Dimension(135, 30));
        statusFilter.setPreferredSize(new Dimension(135, 30));

        filters.add(new JLabel("Search:"));
        filters.add(searchField);
        filters.add(roleFilter);
        filters.add(statusFilter);

        lower.add(metrics, BorderLayout.NORTH);
        lower.add(filters, BorderLayout.SOUTH);

        JPanel combined = new JPanel(new BorderLayout());
        combined.setOpaque(false);
        combined.add(titlePanel, BorderLayout.NORTH);
        combined.add(lower, BorderLayout.SOUTH);

        return combined;
    }

    private JPanel createMetricCard(String title, JLabel valueLabel) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Theme.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                new EmptyBorder(12, 15, 12, 15)
        ));

        JLabel heading = new JLabel(title);
        heading.setFont(Theme.FONT);
        heading.setForeground(Theme.TEXT_MUTED);

        valueLabel.setFont(Theme.FONT_HEADING);
        valueLabel.setForeground(Theme.PRIMARY);

        card.add(heading);
        card.add(Box.createVerticalStrut(7));
        card.add(valueLabel);

        return card;
    }

    private JPanel createTablePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        table.setRowHeight(36);
        table.setFont(Theme.FONT);
        table.setForeground(Theme.TEXT);
        table.setBackground(Theme.SURFACE);
        table.setSelectionBackground(Theme.PRIMARY);
        table.setSelectionForeground(Color.WHITE);
        table.setShowGrid(false);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);

        table.getTableHeader().setFont(Theme.FONT_MEDIUM);
        table.getTableHeader().setBackground(Theme.SURFACE);
        table.getTableHeader().setForeground(Theme.TEXT);

        table.getColumnModel().getColumn(0).setPreferredWidth(115);
        table.getColumnModel().getColumn(1).setPreferredWidth(180);
        table.getColumnModel().getColumn(2).setPreferredWidth(240);
        table.getColumnModel().getColumn(3).setPreferredWidth(110);
        table.getColumnModel().getColumn(4).setPreferredWidth(100);

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JPanel createFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(12, 0, 0, 0));

        JLabel hint = new JLabel(
                "Account creation, editing and status changes require Admin privileges."
        );
        hint.setFont(Theme.FONT);
        hint.setForeground(Theme.TEXT_MUTED);

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );
        actions.setOpaque(false);

        JButton addButton = new JButton("Add User");
        addButton.setBackground(Theme.PRIMARY);
        addButton.setForeground(Color.WHITE);
        addButton.setFocusPainted(false);

        addButton.addActionListener(event -> addUser());

        actions.add(addButton);
        actions.add(editButton);
        actions.add(statusButton);
        actions.add(deleteButton);

        footer.add(hint, BorderLayout.WEST);
        footer.add(actions, BorderLayout.EAST);

        return footer;
    }

    public void refreshData() {
        List<User> users = context.getUserService().getAllUsers();

        long activeCount = users.stream()
                .filter(User::isActive)
                .count();

        totalLabel.setText(String.valueOf(users.size()));
        activeLabel.setText(String.valueOf(activeCount));
        inactiveLabel.setText(
                String.valueOf(users.size() - activeCount)
        );

        refreshTable();
    }

    private void refreshTable() {
        String query = searchField.getText()
                .trim()
                .toLowerCase(java.util.Locale.ROOT);

        String selectedRole = (String) roleFilter.getSelectedItem();
        String selectedStatus = (String) statusFilter.getSelectedItem();

        List<User> users = context.getUserService().getAllUsers()
                .stream()
                .filter(user ->
                        query.isEmpty()
                                || user.getId().toLowerCase(
                                        java.util.Locale.ROOT
                                ).contains(query)
                                || user.getName().toLowerCase(
                                        java.util.Locale.ROOT
                                ).contains(query)
                                || user.getEmail().toLowerCase(
                                        java.util.Locale.ROOT
                                ).contains(query)
                )
                .filter(user ->
                        "All Roles".equals(selectedRole)
                                || user.getRole().equals(selectedRole)
                )
                .filter(user ->
                        "All Statuses".equals(selectedStatus)
                                || ("Active".equals(selectedStatus)
                                    && user.isActive())
                                || ("Inactive".equals(selectedStatus)
                                    && !user.isActive())
                )
                .sorted(Comparator.comparing(
                        User::getName,
                        String.CASE_INSENSITIVE_ORDER
                ))
                .toList();

        tableModel.setRowCount(0);

        for (User user : users) {
            tableModel.addRow(new Object[]{
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getRole(),
                    user.isActive() ? "ACTIVE" : "INACTIVE"
            });
        }

        updateActionAvailability();
    }

    private User getSelectedUser() {
        int selectedRow = table.getSelectedRow();

        if (selectedRow < 0) {
            return null;
        }

        String userId = String.valueOf(
                table.getValueAt(selectedRow, 0)
        );

        try {
            return context.getUserService().findById(userId);
        } catch (java.util.NoSuchElementException exception) {
            refreshData();
            return null;
        }
    }

    private boolean isAdministrator() {
        return operatorSupplier.get() instanceof Admin;
    }

    private void updateActionAvailability() {
        User selected = getSelectedUser();
        boolean admin = isAdministrator();

        editButton.setEnabled(admin && selected != null);
        statusButton.setEnabled(admin && selected != null);
        deleteButton.setEnabled(admin && selected != null);
    }

    private void addUser() {
        if (!requireAdministrator()) {
            return;
        }

        User user = UserDialog.showDialog(
                SwingUtilities.getWindowAncestor(this),
                null
        );

        if (user == null) {
            return;
        }

        try {
            context.getUserService().addUser(user);
            changed("User created successfully.");
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    private void editSelectedUser() {
        if (!requireAdministrator()) {
            return;
        }

        User selected = getSelectedUser();

        if (selected == null) {
            return;
        }

        User updated = UserDialog.showDialog(
                SwingUtilities.getWindowAncestor(this),
                selected
        );

        if (updated == null) {
            return;
        }

        try {
            context.getUserService().updateUser(
                    selected.getId(),
                    updated.getName(),
                    updated.getEmail()
            );

            changed("User details updated successfully.");

        } catch (IllegalArgumentException
                 | java.util.NoSuchElementException exception) {
            showError(exception.getMessage());
        }
    }

    private void toggleSelectedStatus() {
        if (!requireAdministrator()) {
            return;
        }

        User selected = getSelectedUser();

        if (selected == null) {
            return;
        }

        User currentOperator = operatorSupplier.get();

        if (selected.getId().equals(currentOperator.getId())) {
            showError("You cannot deactivate your currently active account.");
            return;
        }

        boolean newStatus = !selected.isActive();

        if (!newStatus
                && selected instanceof Admin
                && isLastActiveAdministrator(selected.getId())) {
            showError("Cannot deactivate the last active administrator.");
            return;
        }

        String action = newStatus ? "activate" : "deactivate";

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to " + action + " this account?\n\n"
                        + selected.getName() + " (" + selected.getId() + ")",
                "Confirm Account Status",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            context.getUserService().updateUserStatus(
                    selected.getId(),
                    newStatus
            );

            changed("User account " + action + "d successfully.");

        } catch (IllegalArgumentException
                 | java.util.NoSuchElementException exception) {
            showError(exception.getMessage());
        }
    }

    private void deleteSelectedUser() {
        if (!requireAdministrator()) {
            return;
        }

        User selected = getSelectedUser();

        if (selected == null) {
            return;
        }

        User currentOperator = operatorSupplier.get();

        if (selected.getId().equals(currentOperator.getId())) {
            showError("You cannot delete your currently active account.");
            return;
        }

        if (selected instanceof Admin
                && selected.isActive()
                && isLastActiveAdministrator(selected.getId())) {
            showError("Cannot delete the last active administrator.");
            return;
        }

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                "Permanently delete this user?\n\n"
                        + "ID: " + selected.getId() + "\n"
                        + "Name: " + selected.getName() + "\n"
                        + "Role: " + selected.getRole() + "\n\n"
                        + "This action cannot be undone.",
                "Confirm User Deletion",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            context.getUserManagementService().deleteUser(
                    selected.getId()
            );

            changed("User deleted successfully.");

        } catch (IllegalArgumentException
                 | IllegalStateException
                 | java.util.NoSuchElementException exception) {
            showError(exception.getMessage());
        }
    }

    private boolean isLastActiveAdministrator(String excludedUserId) {
        return context.getUserService().getAllUsers()
                .stream()
                .filter(user -> user instanceof Admin)
                .filter(User::isActive)
                .filter(user ->
                        !user.getId().equals(excludedUserId))
                .count() == 0;
    }

    private boolean requireAdministrator() {
        if (!isAdministrator()) {
            showError(
                    "Only administrators can manage user accounts."
            );
            return false;
        }

        return true;
    }

    private void changed(String message) {
        refreshData();
        statusMessage.showSuccess(message);
        onDataChanged.run();
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "User Management",
                JOptionPane.ERROR_MESSAGE
        );
    }
}
