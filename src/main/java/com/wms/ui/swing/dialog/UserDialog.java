package com.wms.ui.swing.dialog;

import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import java.awt.*;

public final class UserDialog extends JDialog {

    private final User existingUser;
    private final JTextField idField = new JTextField(22);
    private final JTextField nameField = new JTextField(22);
    private final JTextField emailField = new JTextField(22);
    private final JComboBox<String> roleCombo =
            new JComboBox<>(new String[]{
                    "ADMIN", "MANAGER", "STAFF"
            });

    private User result;

    private UserDialog(Window owner, User existingUser) {
        super(
                owner,
                existingUser == null ? "Add User" : "Edit User",
                ModalityType.APPLICATION_MODAL
        );

        this.existingUser = existingUser;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        buildInterface();
        populateFields();

        pack();
        setLocationRelativeTo(owner);
    }

    public static User showDialog(Window owner, User existingUser) {
        UserDialog dialog = new UserDialog(owner, existingUser);
        dialog.setVisible(true);
        return dialog.result;
    }

    private void buildInterface() {
        JPanel root = new JPanel(new BorderLayout(15, 15));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(22, 25, 22, 25));

        JLabel heading = new JLabel(
                existingUser == null
                        ? "Create a new user account"
                        : "Update user information"
        );
        heading.setFont(Theme.FONT_TITLE);
        heading.setForeground(Theme.TEXT);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 5, 8, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addField(fields, gbc, 0, "User ID", idField);
        addField(fields, gbc, 1, "Full Name", nameField);
        addField(fields, gbc, 2, "Email Address", emailField);
        addField(fields, gbc, 3, "Role", roleCombo);

        idField.setEditable(existingUser == null);
        roleCombo.setEnabled(existingUser == null);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setOpaque(false);

        JButton cancelButton = new JButton("Cancel");
        JButton saveButton = new JButton(
                existingUser == null ? "Create User" : "Save Changes"
        );

        saveButton.setBackground(Theme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.setFocusPainted(false);

        cancelButton.addActionListener(event -> dispose());
        saveButton.addActionListener(event -> saveUser());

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
        if (existingUser == null) {
            roleCombo.setSelectedItem("STAFF");
            return;
        }

        idField.setText(existingUser.getId());
        nameField.setText(existingUser.getName());
        emailField.setText(existingUser.getEmail());
        roleCombo.setSelectedItem(existingUser.getRole());
    }

    private void saveUser() {
        try {
            String id = idField.getText().trim();
            String name = nameField.getText().trim();
            String email = emailField.getText().trim();

            if (existingUser == null) {
                String role = (String) roleCombo.getSelectedItem();

                result = switch (role) {
                    case "ADMIN" -> new Admin(id, name, email);
                    case "MANAGER" ->
                            new WarehouseManager(id, name, email);
                    case "STAFF" ->
                            new WarehouseStaff(id, name, email);
                    default -> throw new IllegalArgumentException(
                            "Please select a valid user role."
                    );
                };
            } else {
                User updated = existingUser.copy();
                updated.setName(name);
                updated.setEmail(email);
                result = updated;
            }

            dispose();

        } catch (IllegalArgumentException | NullPointerException exception) {
            JOptionPane.showMessageDialog(
                    this,
                    exception.getMessage(),
                    "Invalid User Details",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }
}
