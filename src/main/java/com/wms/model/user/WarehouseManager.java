package com.wms.model.user;

public class WarehouseManager extends User {

    public WarehouseManager(String id, String name, String email) {
        super(id, name, email);
    }

    @Override
    public String getRole() {
        return "MANAGER";
    }
}