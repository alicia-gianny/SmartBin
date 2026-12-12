package com.example.smartbin.models;

import com.google.firebase.Timestamp;

public class HistoryRoute {
    private final String routeId;
    private final String routeName;
    private final String status;
    private final String wasteType;
    private final Number totalDistance;
    private final Number stopCount;
    private final Timestamp date;
    private final Timestamp completedAt;
    private final Timestamp cancelledAt;

    public HistoryRoute(String routeId, String routeName, String status, String wasteType,
            Number totalDistance, Number stopCount, Timestamp date, Timestamp completedAt, Timestamp cancelledAt) {
        this.routeId = routeId;
        this.routeName = routeName;
        this.status = status;
        this.wasteType = wasteType;
        this.totalDistance = totalDistance;
        this.stopCount = stopCount;
        this.date = date;
        this.completedAt = completedAt;
        this.cancelledAt = cancelledAt;
    }

    public String getRouteId() {
        return routeId;
    }
    public String getRouteName() {
        return routeName;
    }
    public String getStatus() {
        return status;
    }
    public String getWasteType() {
        return wasteType;
    }
    public Number getTotalDistance() {
        return totalDistance;
    }
    public Number getStopCount() {
        return stopCount;
    }
    public Timestamp getDate() {
        return date;
    }
    public Timestamp getCompletedAt() {
        return completedAt;
    }
    public Timestamp getCancelledAt() {
        return cancelledAt;
    }
    public boolean isCompleted() {
        return "COMPLETED".equals(status);
    }
    public boolean isCancelled() {
        return "CANCELLED".equals(status);
    }
    public Timestamp getEventDate() {
        if (isCompleted()) {
            return completedAt;
        }
        if (isCancelled()) {
            return cancelledAt;
        }
        return null;
    }
    public long getHistoryDate() {
        Timestamp timestamp = getEventDate();
        if (timestamp == null) {
            timestamp = date;
        }
        return timestamp != null ? timestamp.toDate().getTime() : 0L;
    }
}