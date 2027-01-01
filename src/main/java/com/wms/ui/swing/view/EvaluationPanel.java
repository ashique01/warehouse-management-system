package com.wms.ui.swing.view;

import com.wms.ApplicationContext;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.evaluation.EvaluationStatus;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.ui.swing.dialog.EvaluationDialog;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

public final class EvaluationPanel extends JPanel {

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

    private final JComboBox<EmployeeChoice> employeeFilter =
            new JComboBox<>();

    private final JComboBox<String> statusFilter =
            new JComboBox<>(new String[]{
                    "All Statuses",
                    "PENDING_REVIEW",
                    "APPROVED",
                    "REJECTED"
            });

    private final JLabel totalLabel = new JLabel("0");
    private final JLabel pendingLabel = new JLabel("0");
    private final JLabel approvedLabel = new JLabel("0");
    private final JLabel rejectedLabel = new JLabel("0");

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new Object[]{
                            "Evaluation ID",
                            "Employee",
                            "Employee ID",
                            "Week Start",
                            "Performance",
                            "Productivity",
                            "Attendance",
                            "Final Score",
                            "Status"
                    }, 0
            ) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    private final JButton createButton =
            new JButton("Create Evaluation");

    private final JButton approveButton =
            new JButton("Approve");

    private final JButton rejectButton =
            new JButton("Reject");

    private final JButton detailsButton =
            new JButton("View Details");

    public EvaluationPanel(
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

        startDateField.setText(monday.minusDays(28).toString());
        endDateField.setText(monday.plusDays(6).toString());

        add(createHeader(), BorderLayout.NORTH);
        add(createTableArea(), BorderLayout.CENTER);
        add(statusMessage.wrap(createActionBar()), BorderLayout.SOUTH);

        configureTable();
        configureActions();
        populateEmployeeFilter();
        refreshData();
    }

    private boolean canViewAll() {
        User operator = operatorSupplier.get();

        return operator instanceof Admin
                || operator instanceof WarehouseManager;
    }

    private boolean canReview() {
        User operator = operatorSupplier.get();

        return operator instanceof WarehouseManager
                && operator.isActive();
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(0, 15));
        header.setOpaque(false);

        JPanel titleArea = new JPanel();
        titleArea.setLayout(new BoxLayout(titleArea, BoxLayout.Y_AXIS));
        titleArea.setOpaque(false);

        JLabel title = new JLabel("Employee Evaluations");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Weekly performance, productivity and attendance assessments."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        titleArea.add(title);
        titleArea.add(Box.createVerticalStrut(5));
        titleArea.add(subtitle);

        JPanel metrics = new JPanel(new GridLayout(1, 4, 10, 0));
        metrics.setOpaque(false);

        metrics.add(metricCard("Total Evaluations", totalLabel));
        metrics.add(metricCard("Pending Review", pendingLabel));
        metrics.add(metricCard("Approved", approvedLabel));
        metrics.add(metricCard("Rejected", rejectedLabel));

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

        JButton applyButton = new JButton("Apply Filters");
        JButton refreshButton = new JButton("Refresh");

        applyButton.addActionListener(event -> refreshData());
        refreshButton.addActionListener(event -> {
            populateEmployeeFilter();
            refreshData();
        });

        toolbar.add(new JLabel("Search"));
        toolbar.add(searchField);
        toolbar.add(new JLabel("Employee"));
        employeeFilter.setPreferredSize(new Dimension(190, 30));
        toolbar.add(employeeFilter);
        toolbar.add(new JLabel("Status"));
        statusFilter.setPreferredSize(new Dimension(150, 30));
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
                "Final score: Performance 40% · Productivity 35% · Attendance 25%"
        );
        hint.setFont(Theme.FONT);
        hint.setForeground(Theme.TEXT_MUTED);

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );
        actions.setOpaque(false);

        stylePrimary(createButton);
        styleButton(approveButton);
        styleButton(rejectButton);
        styleButton(detailsButton);

        actions.add(createButton);
        actions.add(approveButton);
        actions.add(rejectButton);
        actions.add(detailsButton);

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
        int[] widths = {0, 155, 100, 105, 100, 105, 95, 95, 145};

        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(0).setWidth(0);
    }

    private void configureActions() {
        createButton.addActionListener(event -> createEvaluation());
        approveButton.addActionListener(event -> reviewEvaluation(true));
        rejectButton.addActionListener(event -> reviewEvaluation(false));
        detailsButton.addActionListener(event -> showSelectedDetails());

        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateActionAvailability();
            }
        });

        searchField.getDocument().addDocumentListener(
                new DocumentListener() {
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
                }
        );

        employeeFilter.addActionListener(event -> refreshTable());
        statusFilter.addActionListener(event -> refreshTable());
    }

    private void populateEmployeeFilter() {
        EmployeeChoice previous =
                (EmployeeChoice) employeeFilter.getSelectedItem();

        employeeFilter.removeAllItems();
        employeeFilter.addItem(new EmployeeChoice("", "All Employees"));

        if (!canViewAll()) {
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

    private List<Evaluation> getVisibleEvaluations() {
        User operator = operatorSupplier.get();

        return canViewAll()
                ? context.getEvaluationService().getAllEvaluations()
                : context.getEvaluationService()
                        .getEmployeeEvaluations(operator.getId());
    }

    private void refreshMetrics() {
        List<Evaluation> evaluations = getVisibleEvaluations();

        totalLabel.setText(String.valueOf(evaluations.size()));
        pendingLabel.setText(String.valueOf(count(
                evaluations, EvaluationStatus.PENDING_REVIEW
        )));
        approvedLabel.setText(String.valueOf(count(
                evaluations, EvaluationStatus.APPROVED
        )));
        rejectedLabel.setText(String.valueOf(count(
                evaluations, EvaluationStatus.REJECTED
        )));
    }

    private long count(
            List<Evaluation> evaluations,
            EvaluationStatus status
    ) {
        return evaluations.stream()
                .filter(evaluation -> evaluation.getStatus() == status)
                .count();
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

        List<Evaluation> evaluations = getVisibleEvaluations()
                .stream()
                .filter(evaluation ->
                        !evaluation.getWeekStart().isBefore(range[0])
                                && !evaluation.getWeekStart().isAfter(range[1])
                )
                .filter(evaluation ->
                        employeeId.isEmpty()
                                || evaluation.getEmployeeId().equals(employeeId)
                )
                .filter(evaluation ->
                        "All Statuses".equals(selectedStatus)
                                || evaluation.getStatus().name()
                                        .equals(selectedStatus)
                )
                .filter(evaluation -> matchesSearch(evaluation, query))
                .sorted(Comparator.comparing(
                        Evaluation::getWeekStart
                ).reversed())
                .toList();

        tableModel.setRowCount(0);

        for (Evaluation evaluation : evaluations) {
            tableModel.addRow(new Object[]{
                    evaluation.getEvaluationId(),
                    resolveUserName(evaluation.getEmployeeId()),
                    evaluation.getEmployeeId(),
                    evaluation.getWeekStart(),
                    evaluation.getPerformanceScore(),
                    evaluation.getProductivityScore(),
                    evaluation.getAttendanceScore(),
                    evaluation.getFinalScore(),
                    evaluation.getStatus()
            });
        }

        updateActionAvailability();
    }

    private boolean matchesSearch(Evaluation evaluation, String query) {
        if (query.isEmpty()) {
            return true;
        }

        return evaluation.getEmployeeId().toLowerCase(Locale.ROOT)
                        .contains(query)
                || resolveUserName(evaluation.getEmployeeId())
                        .toLowerCase(Locale.ROOT).contains(query)
                || evaluation.getEvaluationId()
                        .toLowerCase(Locale.ROOT).contains(query)
                || evaluation.getStatus().name()
                        .toLowerCase(Locale.ROOT).contains(query);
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

    private String resolveUserName(String userId) {
        try {
            return context.getUserService().findById(userId).getName();
        } catch (NoSuchElementException exception) {
            return userId;
        }
    }

    private List<User> getActiveEmployees() {
        return context.getUserService().getAllUsers()
                .stream()
                .filter(WarehouseStaff.class::isInstance)
                .filter(User::isActive)
                .sorted(Comparator.comparing(
                        User::getName,
                        String.CASE_INSENSITIVE_ORDER
                ))
                .toList();
    }

    private void createEvaluation() {
        if (!requireManager()) {
            return;
        }

        List<User> employees = getActiveEmployees();

        if (employees.isEmpty()) {
            showError("There are no active warehouse staff accounts.");
            return;
        }

        EvaluationDialog.EvaluationInput input =
                EvaluationDialog.showDialog(
                        SwingUtilities.getWindowAncestor(this),
                        employees
                );

        if (input == null) {
            return;
        }

        try {
            User employee = context.getUserService()
                    .findById(input.employeeId());

            Evaluation evaluation = context.getEvaluationService()
                    .createEvaluation(
                            employee,
                            input.weekStart(),
                            input.performanceScore(),
                            input.productivityScore(),
                            operatorSupplier.get()
                    );

            changed("Evaluation created successfully.\n\n"
                    + "Final score: " + evaluation.getFinalScore()
                    + "\nStatus: " + evaluation.getStatus());

        } catch (IllegalArgumentException
                 | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private void reviewEvaluation(boolean approve) {
        if (!requireManager()) {
            return;
        }

        Evaluation selected = getSelectedEvaluation();

        if (selected == null) {
            showError("Select an evaluation first.");
            return;
        }

        if (selected.getStatus() != EvaluationStatus.PENDING_REVIEW) {
            showError("This evaluation has already been reviewed.");
            return;
        }

        String prompt = approve
                ? "Approval comment (optional):"
                : "Rejection reason (required):";

        JTextArea commentArea = new JTextArea(4, 28);
        commentArea.setLineWrap(true);
        commentArea.setWrapStyleWord(true);

        int result = JOptionPane.showConfirmDialog(
                this,
                new Object[]{prompt, new JScrollPane(commentArea)},
                approve ? "Approve Evaluation" : "Reject Evaluation",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        String comment = commentArea.getText().trim();

        if (!approve && comment.isBlank()) {
            showError("A rejection reason is required.");
            return;
        }

        int confirmation = JOptionPane.showConfirmDialog(
                this,
                (approve
                        ? "Approve this evaluation?"
                        : "Reject this evaluation?")
                        + "\n\nEmployee: "
                        + resolveUserName(selected.getEmployeeId())
                        + "\nWeek: " + selected.getWeekStart()
                        + "\nFinal score: " + selected.getFinalScore(),
                "Confirm Evaluation Review",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirmation != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            if (approve) {
                context.getEvaluationService().approveEvaluation(
                        selected.getEvaluationId(),
                        operatorSupplier.get(),
                        comment
                );
            } else {
                context.getEvaluationService().rejectEvaluation(
                        selected.getEvaluationId(),
                        operatorSupplier.get(),
                        comment
                );
            }

            changed(approve
                    ? "Evaluation approved successfully."
                    : "Evaluation rejected successfully.");

        } catch (IllegalArgumentException
                 | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private Evaluation getSelectedEvaluation() {
        int selectedViewRow = table.getSelectedRow();

        if (selectedViewRow < 0) {
            return null;
        }

        int modelRow = table.convertRowIndexToModel(selectedViewRow);

        String evaluationId = String.valueOf(
                tableModel.getValueAt(modelRow, 0)
        );

        return context.getEvaluationService().findById(evaluationId);
    }

    private void showSelectedDetails() {
        Evaluation evaluation = getSelectedEvaluation();

        if (evaluation == null) {
            showError("Select an evaluation first.");
            return;
        }

        String details = """
                Evaluation ID: %s

                Employee: %s (%s)

                Evaluation period: %s to %s

                Performance score: %s
                Productivity score: %s
                Attendance score: %s
                Final score: %s

                Evaluated by: %s
                Created at: %s

                Status: %s

                Reviewed by: %s
                Reviewed at: %s

                Review comment:
                %s
                """.formatted(
                evaluation.getEvaluationId(),
                resolveUserName(evaluation.getEmployeeId()),
                evaluation.getEmployeeId(),
                evaluation.getWeekStart(),
                evaluation.getWeekEnd(),
                evaluation.getPerformanceScore(),
                evaluation.getProductivityScore(),
                evaluation.getAttendanceScore(),
                evaluation.getFinalScore(),
                resolveUserName(evaluation.getEvaluatedByUserId()),
                evaluation.getCreatedAt(),
                evaluation.getStatus(),
                evaluation.getReviewedByUserId() == null
                        ? "Not reviewed"
                        : resolveUserName(evaluation.getReviewedByUserId()),
                evaluation.getReviewedAt() == null
                        ? "Not reviewed"
                        : evaluation.getReviewedAt(),
                evaluation.getReviewComment().isBlank()
                        ? "No review comment"
                        : evaluation.getReviewComment()
        );

        JTextArea area = new JTextArea(details, 19, 52);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setCaretPosition(0);

        JOptionPane.showMessageDialog(
                this,
                new JScrollPane(area),
                "Evaluation Details",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    private boolean requireManager() {
        if (!canReview()) {
            showError(
                    "Only active warehouse managers can create "
                            + "or review evaluations."
            );
            return false;
        }

        return true;
    }

    private void updateActionAvailability() {
        boolean manager = canReview();

        createButton.setVisible(manager);

        Evaluation selected = getSelectedEvaluation();

        boolean pending = selected != null
                && selected.getStatus() == EvaluationStatus.PENDING_REVIEW;

        approveButton.setVisible(manager);
        rejectButton.setVisible(manager);
        approveButton.setEnabled(manager && pending);
        rejectButton.setEnabled(manager && pending);
        detailsButton.setEnabled(selected != null);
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
                "Evaluation Management",
                JOptionPane.ERROR_MESSAGE
        );
    }
}
