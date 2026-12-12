
package com.example.smartbin.models;

public class RouteStop {

    private final String stopId;
    private final int sequence;
    private final String containerId;
    private final String containerCode;
    private final String address;
    private final Double latitude;
    private final Double longitude;
    private final Number fillLevelAtPlanning;
    private final String status;
    private final String priority;

    private final Container container;

    public RouteStop(
            String stopId,
            int sequence,
            String containerId,
            String containerCode,
            String address,
            Double latitude,
            Double longitude,
            Number fillLevelAtPlanning,
            String status,
            String priority,
            Container container
    ) {
        this.stopId = stopId;
        this.sequence = sequence;
        this.containerId = containerId;
        this.containerCode = containerCode;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.fillLevelAtPlanning = fillLevelAtPlanning;
        this.status = status;
        this.priority = priority;
        this.container = container;
    }

    public String getStopId() {
        return stopId;
    }

    public int getSequence() {
        return sequence;
    }

    public String getContainerId() {
        return containerId;
    }

    public String getContainerCode() {
        return containerCode;
    }

    public String getAddress() {
        return address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public Number getFillLevelAtPlanning() {
        return fillLevelAtPlanning;
    }

    public String getStatus() {
        return status;
    }

    public String getPriority() {
        return priority;
    }

    public Container getContainer() {
        return container;
    }

    public Double getEffectiveLatitude() {
        if (container != null && container.getLatitude() != null) {
            return container.getLatitude();
        }

        return latitude;
    }

    public Double getEffectiveLongitude() {
        if (container != null && container.getLongitude() != null) {
            return container.getLongitude();
        }

        return longitude;
    }

    public String getEffectiveAddress() {
        if (container != null
                && container.getAddress() != null
                && !container.getAddress().isEmpty()) {
            return container.getAddress();
        }

        return address;
    }

    public String getEffectiveContainerCode() {
        if (container != null
                && container.getContainerCode() != null
                && !container.getContainerCode().isEmpty()) {
            return container.getContainerCode();
        }

        return containerCode;
    }

    public Number getEffectiveFillLevel() {
        if (container != null && container.getFillLevel() != null) {
            return container.getFillLevel();
        }

        return fillLevelAtPlanning;
    }
}
