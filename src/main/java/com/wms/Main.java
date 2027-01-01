package com.wms;

import com.wms.persistence.PersistenceCoordinator;
import com.wms.ui.console.ConsoleUI;
import com.wms.ui.swing.SwingUI;

import java.io.IOException;
import java.util.Arrays;

public class Main {

    public static void main(String[] args) {

        boolean consoleMode = Arrays.stream(args)
                .anyMatch("--cli"::equals);

        if (!consoleMode) {
            SwingUI.start();
            return;
        }

        try {
            ApplicationContext context = new ApplicationContext();

            PersistenceCoordinator persistence =
                    new PersistenceCoordinator(context);

            ConsoleUI consoleUI =
                    new ConsoleUI(context, persistence);

            consoleUI.start();

        } catch (IOException | IllegalStateException
                 | IllegalArgumentException exception) {

            System.err.println("\nWMS startup failed.");
            System.err.println("Reason: " + exception.getMessage());

            System.exit(1);
        }
    }
}
