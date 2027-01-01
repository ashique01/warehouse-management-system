package com.wms.ui.swing;

import com.wms.ApplicationContext;
import com.wms.model.user.User;
import com.wms.persistence.PersistenceCoordinator;
import com.wms.ui.swing.dialog.OperatorSelectionDialog;
import com.wms.ui.swing.theme.Theme;
import com.wms.ui.swing.view.DashboardPanel;
import com.wms.ui.swing.view.InventoryPanel;
import com.wms.ui.swing.view.PointsPanel;
import com.wms.ui.swing.view.ReportsPanel;
import com.wms.ui.swing.view.AttendancePanel;
import com.wms.ui.swing.view.EvaluationPanel;
import com.wms.ui.swing.view.UserManagementPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;

public final class MainFrame extends JFrame {

    private final ApplicationContext context;
    private final PersistenceCoordinator persistence;

    private User currentOperator;
    private InventoryPanel inventoryPanel;
    private UserManagementPanel userManagementPanel;
    private AttendancePanel attendancePanel;
    private EvaluationPanel evaluationPanel;
    private PointsPanel pointsPanel;
    private ReportsPanel reportsPanel;

    private final JPanel contentPanel = new JPanel(new BorderLayout());
    private final JLabel operatorLabel = new JLabel();
    private final JLabel statusLabel = new JLabel("Ready");
    private final JButton saveButton = new JButton("Save Data");

    private final java.util.Map<String, JButton> navigationButtons =
            new java.util.LinkedHashMap<>();

    private JButton activeNavigationButton;

    private boolean operationInProgress;

    private boolean saveRequested;

    public MainFrame(
            ApplicationContext context,
            PersistenceCoordinator persistence,
            User currentOperator
    ) {
        super("Warehouse Management System");

        this.context = context;
        this.persistence = persistence;
        this.currentOperator = currentOperator;

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1050, 680));
        setSize(1250, 800);
        setLocationRelativeTo(null);

        contentPanel.setBackground(Theme.BACKGROUND);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BACKGROUND);

        root.add(createSidebar(), BorderLayout.WEST);
        root.add(createMainArea(), BorderLayout.CENTER);

        setContentPane(root);

        updateOperatorLabel();
        navigationButtons.get("Dashboard").doClick();

        saveButton.addActionListener(event -> saveData(false));

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                confirmExit();
            }
        });
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(Theme.SURFACE);
        sidebar.setPreferredSize(new Dimension(225, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(25, 15, 20, 15));

        JLabel brand = new JLabel("WMS");
        brand.setFont(new Font("SansSerif", Font.BOLD, 27));
        brand.setForeground(Theme.PRIMARY);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 10, 4, 0));

        JLabel subtitle = new JLabel("Warehouse Management");
        subtitle.setFont(Theme.FONT);
        subtitle.setForeground(Theme.TEXT_MUTED);
        subtitle.setBorder(BorderFactory.createEmptyBorder(0, 10, 30, 0));

        sidebar.add(brand);
        sidebar.add(subtitle);

        addNavigationButton(sidebar, "Dashboard", this::showDashboard);
        addNavigationButton(sidebar, "Inventory", this::showInventory);
        addNavigationButton(sidebar, "User Management", this::showUserManagement);
        addNavigationButton(sidebar, "Attendance", this::showAttendance);
        addNavigationButton(sidebar, "Evaluations", this::showEvaluations);
        addNavigationButton(sidebar, "Points & Rewards", this::showPoints);
        addNavigationButton(sidebar, "Reports", this::showReports);

        sidebar.add(Box.createVerticalGlue());

        JButton exitButton = new JButton("Exit");
        exitButton.setFont(Theme.FONT_MEDIUM);
        exitButton.setForeground(Color.WHITE);
        exitButton.setBackground(Theme.DANGER);
        exitButton.setFocusPainted(false);
        exitButton.setHorizontalAlignment(SwingConstants.LEFT);
        exitButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 43));
        exitButton.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 10));
        exitButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        exitButton.setToolTipText("Exit WMS safely");
        exitButton.addActionListener(event -> confirmExit());
        sidebar.add(exitButton);
        sidebar.add(Box.createVerticalStrut(12));

        JLabel version = new JLabel("WMS Desktop");
        version.setForeground(Theme.TEXT_MUTED);
        version.setFont(Theme.FONT);
        version.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 0));

        sidebar.add(version);

        return sidebar;
    }

    private void addNavigationButton(
            JPanel sidebar,
            String text,
            Runnable action
    ) {
        JButton button = new JButton(text);

        button.setFont(Theme.FONT_MEDIUM);
        button.setForeground(Theme.TEXT_MUTED);
        button.setBackground(Theme.SURFACE);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 43));
        button.setPreferredSize(new Dimension(195, 43));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(
                        0, 3, 0, 0, Theme.SURFACE
                ),
                BorderFactory.createEmptyBorder(10, 12, 10, 10)
        ));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setOpaque(true);
        button.setRolloverEnabled(true);

        button.getModel().addChangeListener(event -> {
            if (button != activeNavigationButton
                    && button.getModel().isRollover()) {
                button.setBackground(Theme.SURFACE_LIGHT);
            } else if (button != activeNavigationButton) {
                button.setBackground(Theme.SURFACE);
            }
        });

        navigationButtons.put(text, button);

        button.addActionListener(event -> {
            setActiveNavigationButton(button);
            action.run();
        });

        sidebar.add(button);
        sidebar.add(Box.createVerticalStrut(5));
    }

    private void setActiveNavigationButton(JButton selectedButton) {
        if (activeNavigationButton != null) {
            activeNavigationButton.setForeground(Theme.TEXT);
            activeNavigationButton.setBackground(Theme.SURFACE);
            activeNavigationButton.setBorder(
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(
                                    0, 3, 0, 0, Theme.SURFACE
                            ),
                            BorderFactory.createEmptyBorder(
                                    10, 12, 10, 10
                            )
                    )
            );
        }

        activeNavigationButton = selectedButton;

        activeNavigationButton.setForeground(Theme.PRIMARY);
        activeNavigationButton.setBackground(Theme.SURFACE_LIGHT);
        activeNavigationButton.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(
                                0, 3, 0, 0, Theme.PRIMARY
                        ),
                        BorderFactory.createEmptyBorder(
                                10, 12, 10, 10
                        )
                )
        );
    }

    private JPanel createMainArea() {
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BACKGROUND);

        JPanel header = new JPanel(new BorderLayout(15, 10));
        header.setBackground(Theme.SURFACE);
        header.setBorder(BorderFactory.createEmptyBorder(15, 25, 15, 25));

        JLabel applicationTitle = new JLabel("Warehouse Management System");
        applicationTitle.setFont(Theme.FONT_HEADING);
        applicationTitle.setForeground(Theme.TEXT);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        actions.setOpaque(false);

        operatorLabel.setFont(Theme.FONT_MEDIUM);
        operatorLabel.setForeground(Theme.TEXT_MUTED);

        JButton switchButton = new JButton("Switch Operator");
        switchButton.setFont(Theme.FONT);

        switchButton.addActionListener(event -> switchOperator());

        saveButton.setFont(Theme.FONT_MEDIUM);
        saveButton.setBackground(Theme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.setFocusPainted(false);

        actions.add(operatorLabel);
        actions.add(switchButton);
        actions.add(saveButton);

        header.add(applicationTitle, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.SURFACE);
        footer.setBorder(BorderFactory.createEmptyBorder(9, 20, 9, 20));

        statusLabel.setFont(Theme.FONT);
        statusLabel.setForeground(Theme.TEXT_MUTED);

        footer.add(statusLabel, BorderLayout.WEST);

        main.add(header, BorderLayout.NORTH);
        main.add(contentPanel, BorderLayout.CENTER);
        main.add(footer, BorderLayout.SOUTH);

        return main;
    }

    private void showDashboard() {
        contentPanel.removeAll();
        contentPanel.add(new DashboardPanel(context), BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus("Dashboard");
    }

    private void showInventory() {
        inventoryPanel = new InventoryPanel(
                context,
                () -> currentOperator,
                () -> saveData(false)
        );

        contentPanel.removeAll();
        contentPanel.add(inventoryPanel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus("Inventory Management");
    }

    private void showUserManagement() {
        userManagementPanel = new UserManagementPanel(
                context,
                () -> currentOperator,
                () -> saveData(false)
        );

        contentPanel.removeAll();
        contentPanel.add(userManagementPanel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus("User Management");
    }

    private void showAttendance() {
        attendancePanel = new AttendancePanel(
                context,
                () -> currentOperator,
                () -> saveData(false)
        );

        contentPanel.removeAll();
        contentPanel.add(attendancePanel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus("Attendance Management");
    }

    private void showEvaluations() {
        evaluationPanel = new EvaluationPanel(
                context,
                () -> currentOperator,
                () -> saveData(false)
        );

        contentPanel.removeAll();
        contentPanel.add(evaluationPanel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus("Evaluations");
    }

    private void showPoints() {
        pointsPanel = new PointsPanel(
                context,
                () -> currentOperator,
                () -> saveData(false)
        );

        contentPanel.removeAll();
        contentPanel.add(pointsPanel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus("Points & Rewards");
    }

    private void showReports() {
        reportsPanel = new ReportsPanel(
                context,
                () -> currentOperator
        );

        contentPanel.removeAll();
        contentPanel.add(reportsPanel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus("Reports");
    }

    private void showPlaceholder(String moduleName) {
        contentPanel.removeAll();

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Theme.BACKGROUND);

        JPanel message = new JPanel();
        message.setLayout(new BoxLayout(message, BoxLayout.Y_AXIS));
        message.setBackground(Theme.SURFACE);
        message.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(30, 40, 30, 40)
        ));

        JLabel title = new JLabel(moduleName);
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel description = new JLabel(
                "This module will be integrated into the desktop interface.");
        description.setFont(Theme.FONT);
        description.setForeground(Theme.TEXT_MUTED);
        description.setAlignmentX(Component.CENTER_ALIGNMENT);

        message.add(title);
        message.add(Box.createVerticalStrut(12));
        message.add(description);

        panel.add(message);

        contentPanel.add(panel, BorderLayout.CENTER);
        contentPanel.revalidate();
        contentPanel.repaint();

        setStatus(moduleName + " module");
    }

    private void switchOperator() {
        if (operationInProgress) {
            return;
        }

        List<User> activeUsers = context.getUserService()
                .getAllUsers()
                .stream()
                .filter(User::isActive)
                .toList();

        User selected = OperatorSelectionDialog.showDialog(
                this,
                activeUsers
        );

        if (selected == null) {
            return;
        }

        currentOperator = context.getUserService()
                .findById(selected.getId());

        updateOperatorLabel();

        if (inventoryPanel != null) {
            inventoryPanel.refreshData();
        }

        if (userManagementPanel != null) {
            userManagementPanel.refreshData();
        }

        if (attendancePanel != null) {
            attendancePanel.refreshData();
        }

        if (evaluationPanel != null) {
            evaluationPanel.refreshData();
        }

        if (pointsPanel != null) {
            pointsPanel.refreshData();
        }

        if (reportsPanel != null) {
            reportsPanel.refreshData();
        }

        setStatus("Operator changed to " + currentOperator.getName());
    }

    private void updateOperatorLabel() {
        operatorLabel.setText(
                currentOperator.getName()
                        + "  |  "
                        + currentOperator.getRole()
        );
    }

    private void saveData(boolean exitAfterSave) {
        if (operationInProgress) {
            saveRequested = true;
            return;
        }

        setOperationInProgress(true);
        setStatus("Saving application data...");

        SwingWorker<Path, Void> worker = new SwingWorker<>() {

            @Override
            protected Path doInBackground() throws IOException {
                return persistence.save();
            }

            @Override
            protected void done() {
                try {
                    Path snapshot = get();

                    setStatus("Data saved successfully: "
                            + snapshot.getFileName());

                    if (exitAfterSave && !saveRequested) {
                        dispose();
                    }

                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();

                    setStatus("Save interrupted.");
                    showSaveError(exception);

                } catch (ExecutionException exception) {
                    setStatus("Save failed.");

                    Throwable cause = exception.getCause() != null
                            ? exception.getCause()
                            : exception;

                    showSaveError(cause);

                } finally {
                    setOperationInProgress(false);

                    if (saveRequested) {
                        saveRequested = false;
                        saveData(exitAfterSave);
                    }
                }
            }
        };

        worker.execute();
    }

    private void showSaveError(Throwable exception) {
        JOptionPane.showMessageDialog(
                this,
                "Could not save application data.\n"
                        + exception.getMessage(),
                "Save Failed",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private void confirmExit() {
        if (operationInProgress) {
            JOptionPane.showMessageDialog(
                    this,
                    "Please wait for the current operation to finish.",
                    "Operation in Progress",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        Object[] options = {
                "Save and Exit",
                "Exit Without Saving",
                "Cancel"
        };

        int choice = JOptionPane.showOptionDialog(
                this,
                "Would you like to save your changes before exiting?",
                "Exit WMS",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[0]
        );

        if (choice == 0) {
            saveData(true);
        } else if (choice == 1) {
            dispose();
        }
    }

    private void setOperationInProgress(boolean inProgress) {
        operationInProgress = inProgress;
        saveButton.setEnabled(!inProgress);
        setCursor(inProgress
                ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR)
                : Cursor.getDefaultCursor());
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
    }
}
