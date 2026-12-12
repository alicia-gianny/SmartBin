
package com.example.smartbin.models;

public class Route {

    private final String routeId;
    private final String routeName;
    private final String driverId;
    private final String wasteType;
    private final String status;
    private final long date;

    private final Number totalDistance;
    private final Number estimatedDuration;

    private final String encodedPolyline;

    private final String depotName;
    private final Double depotLatitude;
    private final Double depotLongitude;

    public Route(String routeId, String routeName, String driverId, String wasteType, String status,
            long date, Number totalDistance, Number estimatedDuration, String encodedPolyline, String depotName,
            Double depotLatitude, Double depotLongitude) {
        this.routeId = routeId;
        this.routeName = routeName;
        this.driverId = driverId;
        this.wasteType = wasteType;
        this.status = status;
        this.date = date;
        this.totalDistance = totalDistance;
        this.estimatedDuration = estimatedDuration;
        this.encodedPolyline = encodedPolyline;
        this.depotName = depotName;
        this.depotLatitude = depotLatitude;
        this.depotLongitude = depotLongitude;
    }

    public String getRouteId() {
        return routeId;
    }

    public String getRouteName() {
        return routeName;
    }

    public String getDriverId() {
        return driverId;
    }

    public String getWasteType() {
        return wasteType;
    }

    public String getStatus() {
        return status;
    }

    public long getDate() {
        return date;
    }

    public Number getTotalDistance() {
        return totalDistance;
    }

    public Number getEstimatedDuration() {
        return estimatedDuration;
    }

    public String getEncodedPolyline() {
        return encodedPolyline;
    }

    public String getDepotName() {
        return depotName;
    }

    public Double getDepotLatitude() {
        return depotLatitude;
    }

    public Double getDepotLongitude() {
        return depotLongitude;
    }
}
