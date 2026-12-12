package com.example.smartbin.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

public class SimulationContainer {

    private final String id;
    private final String containerCode;
    private final String wasteType;
    private final int fillLevel;
    private final boolean active;
    private final Timestamp lastSensorUpdate;

    public SimulationContainer(String id, String containerCode, String wasteType, int fillLevel,
            boolean active, Timestamp lastSensorUpdate) {
        this.id = id;
        this.containerCode = containerCode;
        this.wasteType = wasteType;
        this.fillLevel = fillLevel;
        this.active = active;
        this.lastSensorUpdate = lastSensorUpdate;
    }

    public static SimulationContainer fromDocument(DocumentSnapshot document) {

        String containerCode = document.getString("containerCode");

        if (containerCode == null) {
            containerCode = document.getId();
        }

        Object fillValue = document.get("fillLevel");

        int fillLevel = fillValue instanceof Number
                ? ((Number) fillValue).intValue()
                : 0;

        return new SimulationContainer(document.getId(), containerCode, document.getString("wasteType"), fillLevel,
                Boolean.TRUE.equals(document.getBoolean("active")), document.getTimestamp("lastSensorUpdate"));
    }

    public String getId() {
        return id;
    }

    public String getContainerCode() {
        return containerCode;
    }

    public String getWasteType() {
        return wasteType;
    }

    public int getFillLevel() {
        return fillLevel;
    }

    public boolean isActive() {
        return active;
    }

    public Timestamp getLastSensorUpdate() {
        return lastSensorUpdate;
    }
}
