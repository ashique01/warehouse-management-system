package com.wms.ui.swing.dialog;

import com.wms.model.user.User;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public final class EvaluationDialog extends JDialog {

    public record EvaluationInput(
            String employeeId,
            LocalDate weekStart,
            BigDecimal performanceScore,
            BigDecimal productivityScore
    ) {}

    private final JComboBox<User> employeeCombo = new JComboBox<>();
    private final JTextField weekField = new JTextField(16);
    private final JTextField performanceField = new JTextField(16);
    private final JTextField productivityField = new JTextField(16);

    private EvaluationInput result;

    private EvaluationDialog(Window owner, List<User> employees) {
        super(owner, "Create Weekly Evaluation", ModalityType.APPLICATION_MODAL);

        employees.forEach(employee -> employeeCombo.addItem(employee));

        employeeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {

                super.getListCellRendererComponent(
                        list, value, index, selected, focus);

                if (value instanceof User user) {
                    setText(user.getName() + " (" + user.getId() + ")");
                }

                return this;
            }
        });

        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(
                java.time.temporal.TemporalAdjusters.previousOrSame(
                        DayOfWeek.MONDAY
                )
        );

        weekField.setText(monday.toString());
        performanceField.setText("80");
        productivityField.setText("80");

        buildInterface();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationRelativeTo(owner);
    }

    public static EvaluationInput showDialog(
            Window owner,
            List<User> employees
    ) {
        EvaluationDialog dialog = new EvaluationDialog(owner, employees);
        dialog.setVisible(true);
        return dialog.result;
    }

    private void buildInterface() {
        JPanel root = new JPanel(new BorderLayout(15, 15));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(22, 25, 22, 25));

        JLabel heading = new JLabel("Create employee evaluation");
        heading.setFont(Theme.FONT_TITLE);
        heading.setForeground(Theme.TEXT);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(9, 5, 9, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addField(fields, gbc, 0, "Employee", employeeCombo);
        addField(fields, gbc, 1, "Week starting (Monday)", weekField);
        addField(fields, gbc, 2, "Performance score (0–100)", performanceField);
        addField(fields, gbc, 3, "Productivity score (0–100)", productivityField);

        JLabel information = new JLabel(
                "Attendance is calculated automatically by the system."
        );
        information.setForeground(Theme.TEXT_MUTED);
        information.setFont(Theme.FONT);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(fields, BorderLayout.CENTER);
        center.add(information, BorderLayout.SOUTH);

        JButton cancel = new JButton("Cancel");
        JButton create = new JButton("Create Evaluation");

        create.setBackground(Theme.PRIMARY);
        create.setForeground(Color.WHITE);
        create.setFocusPainted(false);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(create);

        cancel.addActionListener(event -> dispose());
        create.addActionListener(event -> save());

        root.add(heading, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(create);
    }

    private void addField(
            JPanel panel,
            GridBagConstraints gbc,
            int row,
            String label,
            JComponent component
    ) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;

        JLabel fieldLabel = new JLabel(label);
        fieldLabel.setForeground(Theme.TEXT);
        fieldLabel.setFont(Theme.FONT_MEDIUM);
        panel.add(fieldLabel, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(component, gbc);
    }

    private void save() {
        try {
            User employee = (User) employeeCombo.getSelectedItem();

            if (employee == null) {
                throw new IllegalArgumentException(
                        "Select a warehouse staff member."
                );
            }

            LocalDate weekStart = LocalDate.parse(
                    weekField.getText().trim()
            );

            if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
                throw new IllegalArgumentException(
                        "The evaluation week must start on Monday."
                );
            }

            BigDecimal performance = parseScore(
                    performanceField.getText(), "Performance"
            );

            BigDecimal productivity = parseScore(
                    productivityField.getText(), "Productivity"
            );

            result = new EvaluationInput(
                    employee.getId(),
                    weekStart,
                    performance,
                    productivity
            );

            dispose();

        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(
                    this,
                    exception.getMessage(),
                    "Invalid Evaluation Details",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private BigDecimal parseScore(String value, String field) {
        try {
            BigDecimal score = new BigDecimal(value.trim());

            if (score.compareTo(BigDecimal.ZERO) < 0
                    || score.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new IllegalArgumentException(
                        field + " score must be between 0 and 100."
                );
            }

            return score;

        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    field + " score must be a valid number."
            );
        }
    }
}
