package com.example.smartbin.models;

import com.google.firebase.Timestamp;

public class Container {
    private final String containerId;
    private final String containerCode;
    private final String wasteType;
    private final String address;
    private final Number fillLevel;
    private final Double latitude;
    private final Double longitude;
    private final boolean active;
    private final Timestamp lastSensorUpdate;

    public Container(String containerId, String containerCode, String wasteType, String address,
            Number fillLevel, Double latitude, Double longitude, boolean active) {
        this(containerId, containerCode, wasteType, address, fillLevel,
                latitude, longitude, active, null);
    }

    public Container(String containerId, String containerCode, String wasteType, String address, Number fillLevel,
                     Double latitude, Double longitude, boolean active, Timestamp lastSensorUpdate) {
        this.containerId = containerId;
        this.containerCode = containerCode;
        this.wasteType = wasteType;
        this.address = address;
        this.fillLevel = fillLevel;
        this.latitude = latitude;
        this.longitude = longitude;
        this.active = active;
        this.lastSensorUpdate = lastSensorUpdate;
    }

    public String getContainerId() {
        return containerId;
    }

    public String getContainerCode() {
        return containerCode;
    }

    public String getWasteType() {
        return wasteType;
    }

    public String getAddress() {
        return address;
    }

    public Number getFillLevel() {
        return fillLevel;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public boolean isActive() {
        return active;
    }

    public Timestamp getLastSensorUpdate() {
        return lastSensorUpdate;
    }
}