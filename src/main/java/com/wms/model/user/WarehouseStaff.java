package com.wms.model.user;

public class WarehouseStaff extends User {

    public WarehouseStaff(String id, String name, String email) {
        super(id, name, email);
    }

    @Override
    public String getRole() {
        return "STAFF";
    }
}