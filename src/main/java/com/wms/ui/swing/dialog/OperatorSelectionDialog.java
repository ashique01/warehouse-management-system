package com.wms.ui.swing.dialog;

import com.wms.model.user.User;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public final class OperatorSelectionDialog extends JDialog {

    private User selectedOperator;

    public OperatorSelectionDialog(
            Window owner,
            List<User> activeUsers
    ) {
        super(owner, "Select Operator", ModalityType.APPLICATION_MODAL);

        if (activeUsers == null || activeUsers.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one active user is required.");
        }

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(430, 230);
        setResizable(false);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(15, 15));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(25, 25, 25, 25));

        JLabel title = new JLabel("Welcome to WMS");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel description = new JLabel(
                "Select an active operator to continue.");
        description.setForeground(Theme.TEXT_MUTED);
        description.setFont(Theme.FONT);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(description);

        JComboBox<User> operatorCombo = new JComboBox<>(
                activeUsers.toArray(new User[0]));

        operatorCombo.setFont(Theme.FONT);
        operatorCombo.setBackground(Theme.SURFACE);
        operatorCombo.setForeground(Theme.TEXT);

        operatorCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list,
                    Object value,
                    int index,
                    boolean selected,
                    boolean focused
            ) {
                super.getListCellRendererComponent(
                        list, value, index, selected, focused);

                if (value instanceof User user) {
                    setText(user.getName()
                            + "  |  " + user.getRole()
                            + "  |  " + user.getId());
                }

                return this;
            }
        });

        JButton continueButton = new JButton("Continue");
        continueButton.setFont(Theme.FONT_MEDIUM);
        continueButton.setBackground(Theme.PRIMARY);
        continueButton.setForeground(Color.WHITE);
        continueButton.setFocusPainted(false);

        continueButton.addActionListener(event -> {
            selectedOperator = (User) operatorCombo.getSelectedItem();
            dispose();
        });

        JButton cancelButton = new JButton("Exit");
        cancelButton.setFont(Theme.FONT);
        cancelButton.addActionListener(event -> dispose());

        JPanel buttons = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(cancelButton);
        buttons.add(continueButton);

        root.add(header, BorderLayout.NORTH);
        root.add(operatorCombo, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);

        setContentPane(root);
    }

    public User getSelectedOperator() {
        return selectedOperator;
    }

    public static User showDialog(
            Window owner,
            List<User> activeUsers
    ) {
        OperatorSelectionDialog dialog =
                new OperatorSelectionDialog(owner, activeUsers);

        dialog.setVisible(true);

        return dialog.getSelectedOperator();
    }
}