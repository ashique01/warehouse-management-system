package com.wms.ui.swing.view;

import com.wms.ApplicationContext;
import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.attendance.AttendanceStatus;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.ui.swing.dialog.AttendanceDialog;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

public final class AttendancePanel extends JPanel {

    private record EmployeeChoice(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private final ApplicationContext context;
    private final Supplier<User> operatorSupplier;
    private final StatusMessage statusMessage = new StatusMessage();
    private final Runnable onDataChanged;

    private final JTextField searchField = new JTextField(15);
    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);

    private final JComboBox<String> statusFilter =
            new JComboBox<>(new String[]{
                    "All Statuses",
                    "PRESENT",
                    "LATE",
                    "ABSENT",
                    "APPROVED_LEAVE"
            });

    private final JComboBox<EmployeeChoice> employeeFilter =
            new JComboBox<>();

    private final JLabel totalLabel = new JLabel("0");
    private final JLabel presentLabel = new JLabel("0");
    private final JLabel lateLabel = new JLabel("0");
    private final JLabel absentLabel = new JLabel("0");
    private final JLabel leaveLabel = new JLabel("0");

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new Object[]{
                            "Record ID",
                            "Employee",
                            "Employee ID",
                            "Date",
                            "Status",
                            "Credit",
                            "Recorded By",
                            "Notes"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    private final JButton recordButton = new JButton("Record Attendance");
    private final JButton editButton = new JButton("Edit Selected");
    private final JButton scoreButton = new JButton("Calculate Score");

    public AttendancePanel(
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

        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(
                TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        );

        startDateField.setText(monday.toString());
        endDateField.setText(monday.plusDays(6).toString());

        add(createHeader(), BorderLayout.NORTH);
        add(createTableArea(), BorderLayout.CENTER);
        add(statusMessage.wrap(createActionBar()), BorderLayout.SOUTH);

        configureTable();
        configureActions();
        populateEmployeeFilter();
        refreshData();
    }

    private boolean canManageAttendance() {
        User operator = operatorSupplier.get();

        return operator instanceof Admin
                || operator instanceof WarehouseManager;
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(0, 15));
        header.setOpaque(false);

        JPanel titleArea = new JPanel();
        titleArea.setLayout(new BoxLayout(titleArea, BoxLayout.Y_AXIS));
        titleArea.setOpaque(false);

        JLabel title = new JLabel("Attendance Management");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Record, review and calculate warehouse staff attendance."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        titleArea.add(title);
        titleArea.add(Box.createVerticalStrut(5));
        titleArea.add(subtitle);

        JPanel metrics = new JPanel(new GridLayout(1, 5, 10, 0));
        metrics.setOpaque(false);

        metrics.add(metricCard("Total Records", totalLabel));
        metrics.add(metricCard("Present", presentLabel));
        metrics.add(metricCard("Late", lateLabel));
        metrics.add(metricCard("Absent", absentLabel));
        metrics.add(metricCard("Approved Leave", leaveLabel));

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

        startDateField.setToolTipText("Start date: yyyy-MM-dd");
        endDateField.setToolTipText("End date: yyyy-MM-dd");

        employeeFilter.setPreferredSize(new Dimension(190, 30));
        statusFilter.setPreferredSize(new Dimension(145, 30));

        JButton applyButton = new JButton("Apply Filters");
        JButton refreshButton = new JButton("Refresh");

        applyButton.addActionListener(event -> refreshData());
        refreshButton.addActionListener(event -> {
            populateEmployeeFilter();
            refreshData();
        });

        toolbar.add(searchLabel);
        toolbar.add(searchField);
        toolbar.add(new JLabel("Employee"));
        toolbar.add(employeeFilter);
        toolbar.add(new JLabel("Status"));
        toolbar.add(statusFilter);
        toolbar.add(new JLabel("From"));
        toolbar.add(startDateField);
        toolbar.add(new JLabel("To"));
        toolbar.add(endDateField);
        toolbar.add(applyButton);
        toolbar.add(refreshButton);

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

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.getViewport().setBackground(Theme.SURFACE);
        scrollPane.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        panel.add(toolbar, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createActionBar() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(10, 0, 0, 0));

        JLabel hint = new JLabel(
                "Approved leave is excluded from attendance score calculations."
        );
        hint.setFont(Theme.FONT);
        hint.setForeground(Theme.TEXT_MUTED);

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );
        actions.setOpaque(false);

        stylePrimary(recordButton);
        styleButton(editButton);
        styleButton(scoreButton);

        actions.add(recordButton);
        actions.add(editButton);
        actions.add(scoreButton);

        footer.add(hint, BorderLayout.WEST);
        footer.add(actions, BorderLayout.EAST);

        return footer;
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
        int[] widths = {125, 155, 105, 105, 135, 65, 145, 220};

        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        // Keep the internal record ID available for selection, but out of sight.
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(0).setWidth(0);
    }

    private void configureActions() {
        recordButton.addActionListener(event -> recordAttendance());
        editButton.addActionListener(event -> editAttendance());
        scoreButton.addActionListener(event -> calculateScore());

        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateActionAvailability();
            }
        });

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

        statusFilter.addActionListener(event -> refreshTable());
        employeeFilter.addActionListener(event -> refreshTable());
    }

    private void populateEmployeeFilter() {
        EmployeeChoice previous =
                (EmployeeChoice) employeeFilter.getSelectedItem();

        employeeFilter.removeAllItems();
        employeeFilter.addItem(new EmployeeChoice("", "All Employees"));

        if (!canManageAttendance()) {
            User operator = operatorSupplier.get();

            employeeFilter.addItem(new EmployeeChoice(
                    operator.getId(),
                    operator.getName() + " (" + operator.getId() + ")"
            ));

            employeeFilter.setSelectedIndex(1);
            employeeFilter.setEnabled(false);
            return;
        }

        employeeFilter.setEnabled(true);

        context.getUserService().getAllUsers().stream()
                .filter(WarehouseStaff.class::isInstance)
                .sorted(Comparator.comparing(
                        User::getName,
                        String.CASE_INSENSITIVE_ORDER
                ))
                .forEach(user -> employeeFilter.addItem(
                        new EmployeeChoice(
                                user.getId(),
                                user.getName() + " (" + user.getId() + ")"
                        )
                ));

        if (previous != null) {
            for (int i = 0; i < employeeFilter.getItemCount(); i++) {
                if (employeeFilter.getItemAt(i).id()
                        .equals(previous.id())) {
                    employeeFilter.setSelectedIndex(i);
                    return;
                }
            }
        }

        employeeFilter.setSelectedIndex(0);
    }

    public void refreshData() {
        refreshMetrics();
        refreshTable();
        updateActionAvailability();
    }

    private void refreshMetrics() {
        List<AttendanceRecord> records = getVisibleRecords();

        totalLabel.setText(String.valueOf(records.size()));
        presentLabel.setText(String.valueOf(count(records, AttendanceStatus.PRESENT)));
        lateLabel.setText(String.valueOf(count(records, AttendanceStatus.LATE)));
        absentLabel.setText(String.valueOf(count(records, AttendanceStatus.ABSENT)));
        leaveLabel.setText(String.valueOf(
                count(records, AttendanceStatus.APPROVED_LEAVE)
        ));
    }

    private long count(
            List<AttendanceRecord> records,
            AttendanceStatus status
    ) {
        return records.stream()
                .filter(record -> record.getStatus() == status)
                .count();
    }

    private List<AttendanceRecord> getVisibleRecords() {
        User operator = operatorSupplier.get();

        return context.getAttendanceService().getAllRecords()
                .stream()
                .filter(record ->
                        canManageAttendance()
                                || record.getEmployeeId().equals(operator.getId())
                )
                .toList();
    }

    private void refreshTable() {
        LocalDate[] range;

        try {
            range = readDateRange();
        } catch (IllegalArgumentException exception) {
            tableModel.setRowCount(0);
            updateActionAvailability();
            return;
        }

        String query = searchField.getText()
                .trim()
                .toLowerCase(Locale.ROOT);

        String selectedStatus = (String) statusFilter.getSelectedItem();

        EmployeeChoice selectedEmployee =
                (EmployeeChoice) employeeFilter.getSelectedItem();

        String employeeId = selectedEmployee == null
                ? ""
                : selectedEmployee.id();

        List<AttendanceRecord> records = getVisibleRecords()
                .stream()
                .filter(record ->
                        !record.getAttendanceDate().isBefore(range[0])
                                && !record.getAttendanceDate().isAfter(range[1])
                )
                .filter(record ->
                        employeeId.isEmpty()
                                || record.getEmployeeId().equals(employeeId)
                )
                .filter(record ->
                        "All Statuses".equals(selectedStatus)
                                || record.getStatus().name().equals(selectedStatus)
                )
                .filter(record -> matchesSearch(record, query))
                .sorted(Comparator.comparing(
                        AttendanceRecord::getAttendanceDate
                ).reversed())
                .toList();

        tableModel.setRowCount(0);

        for (AttendanceRecord record : records) {
            tableModel.addRow(new Object[]{
                    record.getRecordId(),
                    resolveUserName(record.getEmployeeId()),
                    record.getEmployeeId(),
                    record.getAttendanceDate(),
                    record.getStatus(),
                    record.getStatus().getAttendanceCredit() + "%",
                    resolveUserName(record.getRecordedByUserId()),
                    record.getNotes()
            });
        }

        updateActionAvailability();
    }

    private boolean matchesSearch(
            AttendanceRecord record,
            String query
    ) {
        if (query.isEmpty()) {
            return true;
        }

        return record.getEmployeeId().toLowerCase(Locale.ROOT).contains(query)
                || resolveUserName(record.getEmployeeId())
                        .toLowerCase(Locale.ROOT).contains(query)
                || record.getRecordId().toLowerCase(Locale.ROOT).contains(query)
                || record.getNotes().toLowerCase(Locale.ROOT).contains(query)
                || record.getStatus().name().toLowerCase(Locale.ROOT).contains(query);
    }

    private String resolveUserName(String userId) {
        try {
            return context.getUserService().findById(userId).getName();
        } catch (NoSuchElementException exception) {
            return userId;
        }
    }

    private LocalDate[] readDateRange() {
        try {
            LocalDate start = LocalDate.parse(startDateField.getText().trim());
            LocalDate end = LocalDate.parse(endDateField.getText().trim());

            if (start.isAfter(end)) {
                throw new IllegalArgumentException(
                        "Start date cannot be after end date."
                );
            }

            return new LocalDate[]{start, end};

        } catch (java.time.format.DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    "Dates must use yyyy-MM-dd format."
            );
        }
    }

    private List<User> getEmployeesForDialog(boolean includeInactive) {
        return context.getUserService().getAllUsers()
                .stream()
                .filter(WarehouseStaff.class::isInstance)
                .filter(user -> includeInactive || user.isActive())
                .sorted(Comparator.comparing(
                        User::getName,
                        String.CASE_INSENSITIVE_ORDER
                ))
                .toList();
    }

    private void recordAttendance() {
        if (!requireManager()) {
            return;
        }

        List<User> employees = getEmployeesForDialog(false);

        if (employees.isEmpty()) {
            showError("There are no active warehouse staff accounts.");
            return;
        }

        AttendanceDialog.AttendanceInput input =
                AttendanceDialog.showDialog(
                        SwingUtilities.getWindowAncestor(this),
                        employees,
                        null
                );

        if (input == null) {
            return;
        }

        try {
            context.getAttendanceService().recordAttendance(
                    input.employeeId(),
                    input.date(),
                    input.status(),
                    operatorSupplier.get().getId(),
                    input.notes()
            );

            changed("Attendance recorded successfully.");

        } catch (IllegalArgumentException | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private void editAttendance() {
        if (!requireManager()) {
            return;
        }

        AttendanceRecord selected = getSelectedRecord();

        if (selected == null) {
            showError("Select an attendance record first.");
            return;
        }

        List<User> employees = getEmployeesForDialog(true);

        AttendanceDialog.AttendanceInput input =
                AttendanceDialog.showDialog(
                        SwingUtilities.getWindowAncestor(this),
                        employees,
                        selected
                );

        if (input == null) {
            return;
        }

        try {
            context.getAttendanceService().updateAttendance(
                    selected.getEmployeeId(),
                    selected.getAttendanceDate(),
                    input.status(),
                    operatorSupplier.get().getId(),
                    input.notes()
            );

            changed("Attendance updated successfully.");

        } catch (IllegalArgumentException | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private AttendanceRecord getSelectedRecord() {
        int selectedViewRow = table.getSelectedRow();

        if (selectedViewRow < 0) {
            return null;
        }

        int modelRow = table.convertRowIndexToModel(selectedViewRow);
        String recordId = String.valueOf(
                tableModel.getValueAt(modelRow, 0)
        );

        return context.getAttendanceService().getAllRecords()
                .stream()
                .filter(record -> record.getRecordId().equals(recordId))
                .findFirst()
                .orElse(null);
    }

    private void calculateScore() {
        LocalDate[] range;

        try {
            range = readDateRange();
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
            return;
        }

        User operator = operatorSupplier.get();
        String employeeId;

        if (canManageAttendance()) {
            EmployeeChoice selected =
                    (EmployeeChoice) employeeFilter.getSelectedItem();

            if (selected == null || selected.id().isBlank()) {
                showError(
                        "Select a specific employee in the Employee filter "
                                + "before calculating their score."
                );
                return;
            }

            employeeId = selected.id();

        } else {
            employeeId = operator.getId();
        }

        try {
            double score = context.getAttendanceService()
                    .calculateAttendanceScore(
                            employeeId,
                            range[0],
                            range[1]
                    );

            String employeeName = resolveUserName(employeeId);

            JOptionPane.showMessageDialog(
                    this,
                    "Employee: " + employeeName + "\n"
                            + "Period: " + range[0] + " to " + range[1] + "\n"
                            + "Attendance Score: "
                            + String.format(Locale.ROOT, "%.2f%%", score)
                            + "\n\nApproved leave is excluded from this calculation.",
                    "Attendance Score",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (IllegalArgumentException | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private boolean requireManager() {
        if (!canManageAttendance()) {
            showError(
                    "Only administrators and warehouse managers "
                            + "can manage attendance."
            );
            return false;
        }

        return true;
    }

    private void updateActionAvailability() {
        boolean manager = canManageAttendance();

        recordButton.setVisible(manager);
        editButton.setVisible(manager);
        editButton.setEnabled(manager && table.getSelectedRow() >= 0);
        scoreButton.setEnabled(true);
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
                "Attendance Management",
                JOptionPane.ERROR_MESSAGE
        );
    }
}
