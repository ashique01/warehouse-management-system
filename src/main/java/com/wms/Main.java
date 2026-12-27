package com.wms;

import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import java.util.ArrayList;
import java.util.List;

public class Main {

    public static void main(String[] args) {

        List<User> users = new ArrayList<>();

        users.add(new Admin("ADM001", "System Administrator",
                "admin@wms.local"));

        users.add(new WarehouseManager("MGR001", "Warehouse Manager",
                "manager@wms.local"));

        users.add(new WarehouseStaff("STF001", "Warehouse Staff",
                "staff@wms.local"));

        System.out.println("======================================");
        System.out.println("     WAREHOUSE MANAGEMENT SYSTEM");
        System.out.println("======================================");

        for (User user : users) {
            System.out.println(user);
        }

        System.out.println("\nApplication started successfully.");
    }
}