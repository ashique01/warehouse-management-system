package com.wms.ui.swing.view;

import com.wms.ApplicationContext;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.service.ReportService;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.function.Supplier;

public final class ReportsPanel extends JPanel {

    private record ReportOption(
            String id,
            String label,
            boolean requiresDateRange
    ) {
        @Override
        public String toString() {
            return label;
        }
    }

    private final ApplicationContext context;
    private final Supplier<User> operatorSupplier;
    private final ReportService reportService;

    private final JComboBox<ReportOption> reportSelector =
            new JComboBox<>();

    private final JTextField startDateField =
            new JTextField(11);

    private final JTextField endDateField =
            new JTextField(11);

    private final JPanel dateRangePanel =
            new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));

    private final JLabel resultLabel =
            new JLabel("Choose a report and select Generate.");

    private final JButton generateButton =
            new JButton("Generate Report");

    private final JButton exportButton =
            new JButton("Export CSV");

    private final JButton openFolderButton =
            new JButton("Open Reports Folder");

    private final DefaultTableModel tableModel =
            new DefaultTableModel() {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final JTable table = new JTable(tableModel);

    private List<List<String>> currentRows;
    private String currentReportName;

    public ReportsPanel(
            ApplicationContext context,
            Supplier<User> operatorSupplier
    ) {
        this.context = context;
        this.operatorSupplier = operatorSupplier;

        this.reportService = new ReportService(
                context.getUserService(),
                context.getInventoryService(),
                context.getAttendanceService(),
                context.getEvaluationService(),
                context.getPointsService(),
                context.getDataDirectory()
        );

        setLayout(new BorderLayout(0, 15));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(25, 25, 20, 25));

        configureTable();
        buildInterface();
        refreshData();
    }

    private void buildInterface() {
        JPanel heading = new JPanel();
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.setOpaque(false);

        JLabel title = new JLabel("Reports");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Generate, preview and export warehouse reports."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        heading.add(title);
        heading.add(Box.createVerticalStrut(5));
        heading.add(subtitle);

        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.setBackground(Theme.SURFACE);
        controls.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(15, 15, 15, 15)
        ));

        JPanel reportRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        reportRow.setOpaque(false);

        JLabel reportLabel = new JLabel("Report:");
        reportLabel.setForeground(Theme.TEXT);
        reportLabel.setFont(Theme.FONT_MEDIUM);

        reportSelector.setFont(Theme.FONT);
        reportSelector.setPreferredSize(new Dimension(270, 34));
        reportSelector.addActionListener(event -> updateDateControls());

        reportRow.add(reportLabel);
        reportRow.add(reportSelector);

        dateRangePanel.setOpaque(false);

        JLabel startLabel = new JLabel("From:");
        startLabel.setForeground(Theme.TEXT);

        JLabel endLabel = new JLabel("To:");
        endLabel.setForeground(Theme.TEXT);

        startDateField.setText(LocalDate.now().minusDays(30).toString());
        endDateField.setText(LocalDate.now().toString());

        startDateField.setToolTipText("Date format: yyyy-MM-dd");
        endDateField.setToolTipText("Date format: yyyy-MM-dd");

        dateRangePanel.add(startLabel);
        dateRangePanel.add(startDateField);
        dateRangePanel.add(endLabel);
        dateRangePanel.add(endDateField);

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        buttonRow.setOpaque(false);

        stylePrimaryButton(generateButton);
        styleSecondaryButton(exportButton);
        styleSecondaryButton(openFolderButton);

        exportButton.setEnabled(false);

        generateButton.addActionListener(event -> generateReport());
        exportButton.addActionListener(event -> exportReport());
        openFolderButton.addActionListener(event -> openReportsFolder());

        buttonRow.add(generateButton);
        buttonRow.add(exportButton);
        buttonRow.add(openFolderButton);

        controls.add(reportRow);
        controls.add(dateRangePanel);
        controls.add(buttonRow);

        JPanel top = new JPanel(new BorderLayout(0, 15));
        top.setOpaque(false);
        top.add(heading, BorderLayout.NORTH);
        top.add(controls, BorderLayout.CENTER);

        JPanel resultsHeader = new JPanel(new BorderLayout());
        resultsHeader.setOpaque(false);

        JLabel resultsTitle = new JLabel("Report Preview");
        resultsTitle.setFont(Theme.FONT_HEADING);
        resultsTitle.setForeground(Theme.TEXT);

        resultLabel.setFont(Theme.FONT);
        resultLabel.setForeground(Theme.TEXT_MUTED);

        resultsHeader.add(resultsTitle, BorderLayout.WEST);
        resultsHeader.add(resultLabel, BorderLayout.EAST);

        JPanel tablePanel = new JPanel(new BorderLayout(0, 10));
        tablePanel.setOpaque(false);
        tablePanel.add(resultsHeader, BorderLayout.NORTH);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scrollPane.getViewport().setBackground(Theme.SURFACE);

        tablePanel.add(scrollPane, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(tablePanel, BorderLayout.CENTER);
    }

    private void configureTable() {
        table.setFont(Theme.FONT);
        table.setForeground(Theme.TEXT);
        table.setBackground(Theme.SURFACE);
        table.setRowHeight(30);
        table.setSelectionBackground(Theme.PRIMARY);
        table.setSelectionForeground(Color.WHITE);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setFillsViewportHeight(true);
        table.setGridColor(Theme.BORDER);

        table.getTableHeader().setFont(Theme.FONT_MEDIUM);
        table.getTableHeader().setBackground(Theme.SURFACE_LIGHT);
        table.getTableHeader().setForeground(Theme.TEXT);
        table.getTableHeader().setReorderingAllowed(false);
    }

    private void stylePrimaryButton(JButton button) {
        button.setFont(Theme.FONT_MEDIUM);
        button.setBackground(Theme.PRIMARY);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void styleSecondaryButton(JButton button) {
        button.setFont(Theme.FONT);
        button.setBackground(Theme.SURFACE_LIGHT);
        button.setForeground(Theme.TEXT);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public void refreshData() {
        User operator = operatorSupplier.get();

        if (operator == null || !operator.isActive()) {
            reportSelector.removeAllItems();
            return;
        }

        reportSelector.removeAllItems();

        if (operator instanceof WarehouseStaff) {
            reportSelector.addItem(new ReportOption(
                    "my_attendance",
                    "My Attendance Report",
                    true
            ));
            reportSelector.addItem(new ReportOption(
                    "my_evaluations",
                    "My Evaluation Report",
                    true
            ));
            reportSelector.addItem(new ReportOption(
                    "my_points",
                    "My Points Report",
                    true
            ));
        } else if (operator instanceof Admin
                || operator instanceof WarehouseManager) {
            reportSelector.addItem(new ReportOption(
                    "inventory",
                    "Inventory Report",
                    false
            ));
            reportSelector.addItem(new ReportOption(
                    "low_stock",
                    "Low Stock Report",
                    false
            ));
            reportSelector.addItem(new ReportOption(
                    "stock_transactions",
                    "Stock Transaction Report",
                    true
            ));
            reportSelector.addItem(new ReportOption(
                    "employees",
                    "Employee Report",
                    false
            ));
            reportSelector.addItem(new ReportOption(
                    "attendance",
                    "Attendance Report",
                    true
            ));
            reportSelector.addItem(new ReportOption(
                    "evaluations",
                    "Evaluation Report",
                    true
            ));
            reportSelector.addItem(new ReportOption(
                    "points",
                    "Points Report",
                    true
            ));
        }

        currentRows = null;
        currentReportName = null;
        tableModel.setRowCount(0);
        tableModel.setColumnCount(0);
        exportButton.setEnabled(false);

        updateDateControls();
    }

    private void updateDateControls() {
        ReportOption selected =
                (ReportOption) reportSelector.getSelectedItem();

        dateRangePanel.setVisible(
                selected != null && selected.requiresDateRange()
        );

        revalidate();
        repaint();
    }

    private void generateReport() {
        ReportOption selected =
                (ReportOption) reportSelector.getSelectedItem();

        if (selected == null) {
            showError("No report is available for the current operator.");
            return;
        }

        try {
            LocalDate startDate = null;
            LocalDate endDate = null;

            if (selected.requiresDateRange()) {
                startDate = LocalDate.parse(startDateField.getText().trim());
                endDate = LocalDate.parse(endDateField.getText().trim());

                if (startDate.isAfter(endDate)) {
                    showError("The start date cannot be after the end date.");
                    return;
                }
            }

            User operator = operatorSupplier.get();

            List<List<String>> rows = switch (selected.id()) {
                case "inventory" -> reportService.inventoryReport();
                case "low_stock" -> reportService.lowStockReport();
                case "stock_transactions" ->
                        reportService.stockTransactionReport(startDate, endDate);
                case "employees" -> reportService.employeeReport();
                case "attendance" ->
                        reportService.attendanceReport(startDate, endDate);
                case "evaluations" ->
                        reportService.evaluationReport(startDate, endDate);
                case "points" ->
                        reportService.pointsReport(startDate, endDate);
                case "my_attendance" ->
                        reportService.employeeAttendanceReport(
                                operator, startDate, endDate);
                case "my_evaluations" ->
                        reportService.employeeEvaluationReport(
                                operator, startDate, endDate);
                case "my_points" ->
                        reportService.employeePointsReport(
                                operator, startDate, endDate);
                default -> throw new IllegalArgumentException(
                        "Unsupported report selection.");
            };

            currentRows = rows;
            currentReportName = selected.id();

            displayRows(rows);

            int recordCount = Math.max(0, rows.size() - 1);
            resultLabel.setText(recordCount + " record(s) found");
            exportButton.setEnabled(true);

        } catch (DateTimeParseException exception) {
            showError("Enter valid dates using yyyy-MM-dd.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            showError(exception.getMessage());
        }
    }

    private void displayRows(List<List<String>> rows) {
        tableModel.setRowCount(0);
        tableModel.setColumnCount(0);

        if (rows == null || rows.isEmpty()) {
            resultLabel.setText("No report data available.");
            exportButton.setEnabled(false);
            return;
        }

        for (String header : rows.get(0)) {
            tableModel.addColumn(header);
        }

        for (int i = 1; i < rows.size(); i++) {
            tableModel.addRow(rows.get(i).toArray());
        }

        for (int column = 0; column < table.getColumnCount(); column++) {
            table.getColumnModel()
                    .getColumn(column)
                    .setPreferredWidth(150);
        }

        table.revalidate();
        table.repaint();
    }

    private void exportReport() {
        if (currentRows == null || currentReportName == null) {
            showError("Generate a report before exporting.");
            return;
        }

        String timestamp = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
        );

        String exportName = currentReportName + "_" + timestamp;

        exportButton.setEnabled(false);
        generateButton.setEnabled(false);
        resultLabel.setText("Exporting CSV...");

        SwingWorker<Path, Void> worker = new SwingWorker<>() {
            @Override
            protected Path doInBackground() throws IOException {
                return reportService.exportCsv(exportName, currentRows);
            }

            @Override
            protected void done() {
                generateButton.setEnabled(true);
                exportButton.setEnabled(currentRows != null);

                try {
                    Path exportedFile = get();

                    resultLabel.setText(
                            "Exported: " + exportedFile.getFileName()
                    );

                    JOptionPane.showMessageDialog(
                            ReportsPanel.this,
                            "CSV report exported successfully.\n\n"
                                    + exportedFile.toAbsolutePath(),
                            "Export Complete",
                            JOptionPane.INFORMATION_MESSAGE
                    );

                } catch (Exception exception) {
                    Throwable cause = exception.getCause() != null
                            ? exception.getCause()
                            : exception;

                    showError("CSV export failed: " + cause.getMessage());
                    resultLabel.setText("Export failed.");
                }
            }
        };

        worker.execute();
    }

    private void openReportsFolder() {
        try {
            Path reportsDirectory = context.getDataDirectory()
                    .resolve("reports");

            java.nio.file.Files.createDirectories(reportsDirectory);

            if (!Desktop.isDesktopSupported()) {
                showError("Opening folders is not supported on this system.");
                return;
            }

            Desktop.getDesktop().open(reportsDirectory.toFile());

        } catch (IOException | UnsupportedOperationException exception) {
            showError("Could not open the reports folder: "
                    + exception.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message == null ? "An unexpected error occurred." : message,
                "Report Management",
                JOptionPane.WARNING_MESSAGE
        );
    }
}
