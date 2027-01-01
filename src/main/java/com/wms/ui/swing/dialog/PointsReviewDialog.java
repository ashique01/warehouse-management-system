package com.wms.ui.swing.dialog;

import com.wms.model.points.PointsTransaction;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class PointsReviewDialog extends JDialog {

    public record ReviewInput(
            boolean approved,
            String comment
    ) {
    }

    private ReviewInput result;

    private PointsReviewDialog(
            Window owner,
            PointsTransaction transaction
    ) {
        super(owner, "Review Points Transaction",
                ModalityType.APPLICATION_MODAL);

        setSize(510, 470);
        setResizable(false);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Theme.BACKGROUND);
        root.setBorder(new EmptyBorder(22, 24, 20, 24));

        JLabel title = new JLabel("Review Transaction");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel subtitle = new JLabel(
                "Review the proposal before making a decision."
        );
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);

        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.add(title);
        heading.add(Box.createVerticalStrut(5));
        heading.add(subtitle);

        JTextArea details = new JTextArea(
                "Transaction ID: " + transaction.getTransactionId()
                        + "\nEmployee ID: " + transaction.getEmployeeId()
                        + "\nType: " + transaction.getType()
                        + "\nPoints: " + transaction.getPoints()
                        + "\nReason: " + transaction.getReason()
                        + "\nCreated by: " + transaction.getCreatedByUserId()
                        + "\nCreated at: " + transaction.getCreatedAt()
                        + "\nStatus: " + transaction.getStatus()
        );

        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setFont(Theme.FONT);
        details.setBackground(Theme.SURFACE);
        details.setForeground(Theme.TEXT);
        details.setBorder(new EmptyBorder(12, 12, 12, 12));

        JTextArea commentArea = new JTextArea(4, 30);
        commentArea.setLineWrap(true);
        commentArea.setWrapStyleWord(true);
        commentArea.setFont(Theme.FONT);
        commentArea.setBackground(Theme.SURFACE_LIGHT);
        commentArea.setForeground(Theme.TEXT);
        commentArea.setCaretColor(Theme.TEXT);
        commentArea.setBorder(new EmptyBorder(8, 9, 8, 9));

        JLabel commentLabel = new JLabel(
                "Review comment (required for rejection)"
        );
        commentLabel.setForeground(Theme.TEXT);

        JPanel commentPanel = new JPanel(new BorderLayout(0, 7));
        commentPanel.setOpaque(false);
        commentPanel.add(commentLabel, BorderLayout.NORTH);
        commentPanel.add(new JScrollPane(commentArea), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(new JScrollPane(details), BorderLayout.CENTER);
        center.add(commentPanel, BorderLayout.SOUTH);

        JButton cancelButton = new JButton("Cancel");
        JButton rejectButton = new JButton("Reject");
        JButton approveButton = new JButton("Approve");

        cancelButton.addActionListener(event -> dispose());

        approveButton.addActionListener(event -> {
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "Approve this transaction?",
                    "Confirm Approval",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
            );

            if (choice == JOptionPane.YES_OPTION) {
                result = new ReviewInput(
                        true,
                        commentArea.getText().trim()
                );
                dispose();
            }
        });

        rejectButton.addActionListener(event -> {
            String reason = commentArea.getText().trim();

            if (reason.isEmpty()) {
                JOptionPane.showMessageDialog(
                        this,
                        "A rejection reason is required.",
                        "Validation",
                        JOptionPane.WARNING_MESSAGE
                );
                return;
            }

            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "Reject this transaction?",
                    "Confirm Rejection",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );

            if (choice == JOptionPane.YES_OPTION) {
                result = new ReviewInput(false, reason);
                dispose();
            }
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setOpaque(false);
        actions.add(cancelButton);
        actions.add(rejectButton);
        actions.add(approveButton);

        root.add(heading, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
    }

    public static ReviewInput showDialog(
            Window owner,
            PointsTransaction transaction
    ) {
        PointsReviewDialog dialog =
                new PointsReviewDialog(owner, transaction);

        dialog.setVisible(true);
        return dialog.result;
    }
}
