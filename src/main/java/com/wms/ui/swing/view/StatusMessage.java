package com.wms.ui.swing.view;

import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class StatusMessage extends JPanel {

    private final JLabel messageLabel = new JLabel();

    public StatusMessage() {
        super(new BorderLayout());

        setOpaque(true);
        setBackground(Theme.SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                new EmptyBorder(9, 12, 9, 12)
        ));

        messageLabel.setFont(Theme.FONT_MEDIUM);
        add(messageLabel, BorderLayout.CENTER);

        setVisible(false);
    }

    public JPanel wrap(JComponent footer) {
        JPanel container = new JPanel(new BorderLayout(0, 8));
        container.setOpaque(false);
        container.add(this, BorderLayout.NORTH);
        container.add(footer, BorderLayout.CENTER);
        return container;
    }

    public void showSuccess(String message) {
        showMessage("✓  " + message, Theme.SUCCESS);
    }

    public void showWarning(String message) {
        showMessage("!  " + message, Theme.WARNING);
    }

    public void showError(String message) {
        showMessage("✕  " + message, Theme.DANGER);
    }

    public void clear() {
        messageLabel.setText("");
        setVisible(false);
        revalidate();
        repaint();
    }

    private void showMessage(String message, Color foreground) {
        messageLabel.setText(message);
        messageLabel.setForeground(foreground);
        setVisible(true);
        revalidate();
        repaint();
    }
}
