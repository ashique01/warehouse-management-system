package com.wms.ui.swing.dialog;

import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.attendance.AttendanceStatus;
import com.wms.model.user.User;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;

public final class AttendanceDialog extends JDialog {

    public record AttendanceInput(
            String employeeId,
            LocalDate date,
            AttendanceStatus status,
            String notes
    ) {
    }

    private final AttendanceRecord existingRecord;

    private final JComboBox<User> employeeCombo = new JComboBox<>();
    private final JTextField dateField = new JTextField(16);
    private final JComboBox<AttendanceStatus> statusCombo =
            new JComboBox<>(AttendanceStatus.values());
    private final JTextArea notesArea = new JTextArea(4, 22);

    private AttendanceInput result;

    private AttendanceDialog(
            Window owner,
            List<User> employees,
            AttendanceRecord existingRecord
    ) {
        super(
                owner,
                existingRecord == null
                        ? "Record Attendance"
                        : "Update Attendance",
                ModalityType.APPLICATION_MODAL
        );

        this.existingRecord = existingRecord;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        for (User employee : employees) {
            employeeCombo.addItem(employee);
        }

        employeeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list,
                    Object value,
                    int index,
                    boolean selected,
                    boolean focus
            ) {
                super.getListCellRendererComponent(
                        list, value, index, selected, focus
                );

                if (value instanceof User user) {
                    setText(user.getName() + "  (" + user.getId() + ")");
                }

                return this;
            }
        });

        buildInterface();
        populateFields();

        pack();
        setLocationRelativeTo(owner);
    }

    public static AttendanceInput showDialog(
            Window owner,
            List<User> employees,
            AttendanceRecord existingRecord
    ) {
        AttendanceDialog dialog = new AttendanceDialog(
                owner, employees, existingRecord
        );

        dialog.setVisible(true);
        return dialog.result;
    }

    private void buildInterface() {
        JPanel root = new JPanel(new BorderLayout(15, 15));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(22, 25, 22, 25));

        JLabel heading = new JLabel(
                existingRecord == null
                        ? "Create an attendance record"
                        : "Update attendance details"
        );
        heading.setFont(Theme.FONT_TITLE);
        heading.setForeground(Theme.TEXT);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 5, 8, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addField(fields, gbc, 0, "Employee", employeeCombo);
        addField(fields, gbc, 1, "Attendance Date", dateField);
        addField(fields, gbc, 2, "Status", statusCombo);

        notesArea.setLineWrap(true);
        notesArea.setWrapStyleWord(true);
        notesArea.setFont(Theme.FONT);

        JScrollPane notesScroll = new JScrollPane(notesArea);
        addField(fields, gbc, 3, "Notes", notesScroll);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setOpaque(false);

        JButton cancelButton = new JButton("Cancel");
        JButton saveButton = new JButton(
                existingRecord == null ? "Record Attendance" : "Save Changes"
        );

        saveButton.setBackground(Theme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.setFocusPainted(false);

        cancelButton.addActionListener(event -> dispose());
        saveButton.addActionListener(event -> save());

        actions.add(cancelButton);
        actions.add(saveButton);

        root.add(heading, BorderLayout.NORTH);
        root.add(fields, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(saveButton);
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

    private void populateFields() {
        if (existingRecord == null) {
            dateField.setText(LocalDate.now().toString());
            statusCombo.setSelectedItem(AttendanceStatus.PRESENT);
            return;
        }

        for (int i = 0; i < employeeCombo.getItemCount(); i++) {
            User employee = employeeCombo.getItemAt(i);

            if (employee.getId().equals(existingRecord.getEmployeeId())) {
                employeeCombo.setSelectedIndex(i);
                break;
            }
        }

        employeeCombo.setEnabled(false);
        dateField.setText(existingRecord.getAttendanceDate().toString());
        dateField.setEditable(false);
        statusCombo.setSelectedItem(existingRecord.getStatus());
        notesArea.setText(existingRecord.getNotes());
    }

    private void save() {
        try {
            User employee = (User) employeeCombo.getSelectedItem();

            if (employee == null) {
                throw new IllegalArgumentException(
                        "Select a warehouse staff member."
                );
            }

            LocalDate date = LocalDate.parse(dateField.getText().trim());

            AttendanceStatus status =
                    (AttendanceStatus) statusCombo.getSelectedItem();

            if (status == null) {
                throw new IllegalArgumentException(
                        "Select an attendance status."
                );
            }

            result = new AttendanceInput(
                    employee.getId(),
                    date,
                    status,
                    notesArea.getText().trim()
            );

            dispose();

        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(
                    this,
                    "Please check the attendance details.\n"
                            + exception.getMessage(),
                    "Invalid Attendance Details",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }
}
