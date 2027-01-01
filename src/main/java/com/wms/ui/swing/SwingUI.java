package com.wms.ui.swing;

import com.wms.ApplicationContext;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.persistence.PersistenceCoordinator;
import com.wms.ui.swing.dialog.InitialAdminDialog;
import com.wms.ui.swing.dialog.OperatorSelectionDialog;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutionException;

public final class SwingUI {

    private SwingUI() {
    }

    public static void start() {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println(
                    "Cannot start Swing interface in a headless environment.");
            System.exit(1);
            return;
        }

        SwingUtilities.invokeLater(SwingUI::initialize);
    }

    private static void initialize() {
        setSystemLookAndFeel();

        JDialog loadingDialog = new JDialog(
                (Frame) null,
                "Starting WMS",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        JLabel loadingLabel = new JLabel(
                "Loading application data...",
                SwingConstants.CENTER
        );

        loadingLabel.setBorder(
                BorderFactory.createEmptyBorder(25, 35, 25, 35)
        );

        loadingDialog.add(loadingLabel);
        loadingDialog.setDefaultCloseOperation(
                WindowConstants.DO_NOTHING_ON_CLOSE
        );
        loadingDialog.pack();
        loadingDialog.setLocationRelativeTo(null);

        SwingWorker<StartupState, Void> worker = new SwingWorker<>() {

            @Override
            protected StartupState doInBackground() throws Exception {
                ApplicationContext context = new ApplicationContext();

                PersistenceCoordinator persistence =
                        new PersistenceCoordinator(context);

                return new StartupState(context, persistence);
            }

            @Override
            protected void done() {
                loadingDialog.dispose();

                try {
                    StartupState state = get();
                    continueStartup(state.context(), state.persistence());

                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showStartupError(exception);

                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause() != null
                            ? exception.getCause()
                            : exception;

                    showStartupError(cause);
                }
            }
        };

        worker.execute();
        loadingDialog.setVisible(true);
    }

    private static void continueStartup(
            ApplicationContext context,
            PersistenceCoordinator persistence
    ) {
        List<User> activeUsers = context.getUserService()
                .getAllUsers()
                .stream()
                .filter(User::isActive)
                .toList();

        if (context.getUserService().getUserCount() == 0) {
            Admin administrator = InitialAdminDialog.showDialog(null);

            if (administrator == null) {
                return;
            }

            try {
                context.getUserService().addUser(administrator);

                User storedAdministrator = context.getUserService()
                        .findById(administrator.getId());

                saveInitialAdministrator(
                        context,
                        persistence,
                        storedAdministrator
                );

            } catch (IllegalArgumentException exception) {
                JOptionPane.showMessageDialog(
                        null,
                        exception.getMessage(),
                        "Administrator Setup Failed",
                        JOptionPane.ERROR_MESSAGE
                );
            }

            return;
        }

        if (activeUsers.isEmpty()) {
            JOptionPane.showMessageDialog(
                    null,
                    "No active users are available.\n"
                            + "An existing administrator must reactivate an account.",
                    "No Active Operators",
                    JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        User selected = OperatorSelectionDialog.showDialog(
                null,
                activeUsers
        );

        if (selected == null) {
            return;
        }

        User storedOperator = context.getUserService()
                .findById(selected.getId());

        launchMainFrame(context, persistence, storedOperator);
    }

    private static void saveInitialAdministrator(
            ApplicationContext context,
            PersistenceCoordinator persistence,
            User administrator
    ) {
        JDialog savingDialog = new JDialog(
                (Frame) null,
                "Initial Setup",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        savingDialog.add(new JLabel(
                "Saving initial administrator...",
                SwingConstants.CENTER
        ));

        savingDialog.setSize(330, 100);
        savingDialog.setLocationRelativeTo(null);
        savingDialog.setDefaultCloseOperation(
                WindowConstants.DO_NOTHING_ON_CLOSE
        );

        SwingWorker<Void, Void> worker = new SwingWorker<>() {

            @Override
            protected Void doInBackground() throws IOException {
                persistence.save();
                return null;
            }

            @Override
            protected void done() {
                savingDialog.dispose();

                try {
                    get();

                    launchMainFrame(
                            context,
                            persistence,
                            administrator
                    );

                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();

                    showInitialSaveWarning(
                            context,
                            persistence,
                            administrator,
                            exception
                    );

                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause() != null
                            ? exception.getCause()
                            : exception;

                    showInitialSaveWarning(
                            context,
                            persistence,
                            administrator,
                            cause
                    );
                }
            }
        };

        worker.execute();
        savingDialog.setVisible(true);
    }

    private static void showInitialSaveWarning(
            ApplicationContext context,
            PersistenceCoordinator persistence,
            User administrator,
            Throwable exception
    ) {
        JOptionPane.showMessageDialog(
                null,
                "The administrator was created in memory, but the initial "
                        + "save failed.\n\n"
                        + exception.getMessage()
                        + "\n\nSave the data before exiting.",
                "Initial Save Failed",
                JOptionPane.WARNING_MESSAGE
        );

        launchMainFrame(context, persistence, administrator);
    }

    private static void launchMainFrame(
            ApplicationContext context,
            PersistenceCoordinator persistence,
            User operator
    ) {
        MainFrame frame = new MainFrame(
                context,
                persistence,
                operator
        );

        frame.setVisible(true);
    }

    private static void showStartupError(Throwable exception) {
        JOptionPane.showMessageDialog(
                null,
                "WMS could not start.\n\n"
                        + exception.getMessage(),
                "Startup Failed",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private static void setSystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(
                    UIManager.getSystemLookAndFeelClassName()
            );
        } catch (Exception exception) {
            // Swing will use its default look and feel.
        }
    }

    private record StartupState(
            ApplicationContext context,
            PersistenceCoordinator persistence
    ) {
    }
}
