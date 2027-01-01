package com.wms.ui.swing.dialog;

import com.wms.model.user.Admin;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import java.awt.*;

public final class InitialAdminDialog extends JDialog {

    private Admin administrator;

    private final JTextField idField = new JTextField();
    private final JTextField nameField = new JTextField();
    private final JTextField emailField = new JTextField();

    public InitialAdminDialog(Window owner) {
        super(owner, "Initial Administrator Setup",
                ModalityType.APPLICATION_MODAL);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(450, 330);
        setResizable(false);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(15, 20));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(25, 25, 25, 25));

        JLabel title = new JLabel("Create Administrator");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel description = new JLabel(
                "Set up the first administrator for this WMS installation.");
        description.setForeground(Theme.TEXT_MUTED);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(description);

        styleField(idField);
        styleField(nameField);
        styleField(emailField);

        JPanel fields = new JPanel(new GridLayout(3, 2, 12, 15));
        fields.setOpaque(false);

        addField(fields, "Administrator ID", idField);
        addField(fields, "Full name", nameField);
        addField(fields, "Email address", emailField);

        JButton createButton = new JButton("Create Administrator");
        createButton.setBackground(Theme.PRIMARY);
        createButton.setForeground(Color.WHITE);
        createButton.setFont(Theme.FONT_MEDIUM);
        createButton.setFocusPainted(false);

        createButton.addActionListener(event -> createAdministrator());

        JButton cancelButton = new JButton("Exit");
        cancelButton.addActionListener(event -> dispose());

        JPanel buttons = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(cancelButton);
        buttons.add(createButton);

        root.add(header, BorderLayout.NORTH);
        root.add(fields, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void addField(
            JPanel panel,
            String label,
            JTextField field
    ) {
        JLabel fieldLabel = new JLabel(label);
        fieldLabel.setForeground(Theme.TEXT);
        fieldLabel.setFont(Theme.FONT_MEDIUM);

        panel.add(fieldLabel);
        panel.add(field);
    }

    private void styleField(JTextField field) {
        field.setFont(Theme.FONT);
        field.setBackground(Theme.SURFACE);
        field.setForeground(Theme.TEXT);
        field.setCaretColor(Theme.TEXT);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(8, 9, 8, 9)
        ));
    }

    private void createAdministrator() {
        try {
            administrator = new Admin(
                    idField.getText(),
                    nameField.getText(),
                    emailField.getText()
            );

            dispose();

        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(
                    this,
                    exception.getMessage(),
                    "Invalid Administrator Details",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public Admin getAdministrator() {
        return administrator;
    }

    public static Admin showDialog(Window owner) {
        InitialAdminDialog dialog = new InitialAdminDialog(owner);
        dialog.setVisible(true);

        return dialog.getAdministrator();
    }
}