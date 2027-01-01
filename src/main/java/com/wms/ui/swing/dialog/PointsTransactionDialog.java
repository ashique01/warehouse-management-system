package com.wms.ui.swing.dialog;

import com.wms.model.user.User;
import com.wms.model.user.WarehouseStaff;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

public final class PointsTransactionDialog extends JDialog {

    public record TransactionInput(
            String employeeId,
            int points,
            String reason
    ) {
    }

    private record EmployeeChoice(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private final JComboBox<EmployeeChoice> employeeCombo =
            new JComboBox<>();

    private final JSpinner pointsSpinner =
            new JSpinner(new SpinnerNumberModel(10, 1, 1_000_000, 1));

    private final JTextArea reasonArea = new JTextArea(4, 25);

    private TransactionInput result;

    private PointsTransactionDialog(
            Window owner,
            List<User> employees,
            String type
    ) {
        super(owner, type + " Proposal", ModalityType.APPLICATION_MODAL);

        setSize(470, 390);
        setResizable(false);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(new EmptyBorder(22, 24, 20, 24));

        JLabel title = new JLabel("Create " + type + " Proposal");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "The transaction will remain pending until manager approval."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.add(title);
        heading.add(Box.createVerticalStrut(6));
        heading.add(subtitle);

        for (User user : employees) {
            if (user instanceof WarehouseStaff && user.isActive()) {
                employeeCombo.addItem(new EmployeeChoice(
                        user.getId(),
                        user.getName() + " (" + user.getId() + ")"
                ));
            }
        }

        reasonArea.setLineWrap(true);
        reasonArea.setWrapStyleWord(true);
        reasonArea.setFont(Theme.FONT);
        reasonArea.setBackground(Theme.SURFACE_LIGHT);
        reasonArea.setForeground(Theme.TEXT);
        reasonArea.setCaretColor(Theme.TEXT);
        reasonArea.setBorder(new EmptyBorder(8, 9, 8, 9));

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(9, 0, 9, 10);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;

        addField(fields, gbc, "Warehouse Staff", employeeCombo);
        addField(fields, gbc, "Points", pointsSpinner);
        addField(fields, gbc, "Reason", new JScrollPane(reasonArea));

        JButton cancelButton = new JButton("Cancel");
        JButton createButton = new JButton("Create Proposal");

        cancelButton.addActionListener(event -> dispose());
        createButton.addActionListener(event -> submit());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setOpaque(false);
        actions.add(cancelButton);
        actions.add(createButton);

        root.add(heading, BorderLayout.NORTH);
        root.add(fields, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void addField(
            JPanel panel,
            GridBagConstraints gbc,
            String label,
            JComponent component
    ) {
        JLabel fieldLabel = new JLabel(label);
        fieldLabel.setFont(Theme.FONT_MEDIUM);
        fieldLabel.setForeground(Theme.TEXT);

        gbc.weightx = 0;
        gbc.gridx = 0;
        panel.add(fieldLabel, gbc);

        gbc.weightx = 1;
        gbc.gridx = 1;
        gbc.insets = new Insets(9, 0, 9, 0);
        component.setPreferredSize(new Dimension(260, 32));
        panel.add(component, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(9, 0, 9, 10);
    }

    private void submit() {
        EmployeeChoice employee =
                (EmployeeChoice) employeeCombo.getSelectedItem();

        if (employee == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "No active warehouse staff members are available.",
                    "No Employees",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        String reason = reasonArea.getText().trim();

        if (reason.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "A transaction reason is required.",
                    "Validation",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        result = new TransactionInput(
                employee.id(),
                (Integer) pointsSpinner.getValue(),
                reason
        );

        dispose();
    }

    public static TransactionInput showDialog(
            Window owner,
            List<User> employees,
            String type
    ) {
        PointsTransactionDialog dialog =
                new PointsTransactionDialog(owner, employees, type);

        dialog.setVisible(true);
        return dialog.result;
    }
}
