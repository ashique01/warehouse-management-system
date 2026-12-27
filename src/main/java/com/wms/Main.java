
package com.wms;

import java.io.IOException;

public class Main {

    public static void main(String[] args) {

        System.out.println("======================================");
        System.out.println("     WAREHOUSE MANAGEMENT SYSTEM");
        System.out.println("======================================");

        try {
            ApplicationContext context = new ApplicationContext();

            System.out.println("\nApplication started successfully.");
            System.out.println("--------------------------------------");

            System.out.println(
                    "Data directory: "
                            + context.getDataDirectory()
            );

            System.out.println("\nLoaded records:");
            System.out.println(
                    "Users:               "
                            + context.getUserService().getUserCount()
            );
            System.out.println(
                    "Products:            "
                            + context.getInventoryService().getProductCount()
            );
            System.out.println(
                    "Stock transactions:  "
                            + context.getInventoryService().getTransactionCount()
            );
            System.out.println(
                    "Attendance records:   "
                            + context.getAttendanceService().getRecordCount()
            );
            System.out.println(
                    "Evaluations:          "
                            + context.getEvaluationService().getEvaluationCount()
            );
            System.out.println(
                    "Points transactions: "
                            + context.getPointsService().getTransactionCount()
            );

            System.out.println("--------------------------------------");

        } catch (IOException | IllegalStateException
                 | IllegalArgumentException exception) {

            System.err.println("\nApplication startup failed.");
            System.err.println("Reason: " + exception.getMessage());
            System.exit(1);
        }
    }
}
