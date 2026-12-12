package com.example.smartbin.models;

public class HomeDashboard {

    private final String firstName;
    private final RouteInfo currentRoute;
    private final Integer pendingStops;
    private final Integer urgentContainers;

    public HomeDashboard(String firstName, RouteInfo currentRoute, Integer pendingStops, Integer urgentContainers) {
        this.firstName = firstName;
        this.currentRoute = currentRoute;
        this.pendingStops = pendingStops;
        this.urgentContainers = urgentContainers;
    }

    public String getFirstName() {
        return firstName;
    }

    public RouteInfo getCurrentRoute() {
        return currentRoute;
    }

    public Integer getPendingStops() {
        return pendingStops;
    }

    public Integer getUrgentContainers() {
        return urgentContainers;
    }

    public static class RouteInfo {
        private final String routeId;
        private final String routeName;
        private final String wasteType;
        private final Number totalDistance;
        private final Number estimatedDuration;
        private final String status;
        private final long routeDate;

        public RouteInfo(String routeId, String routeName, String wasteType, Number totalDistance, Number estimatedDuration, String status, long routeDate) {
            this.routeId = routeId;
            this.routeName = routeName;
            this.wasteType = wasteType;
            this.totalDistance = totalDistance;
            this.estimatedDuration = estimatedDuration;
            this.status = status;
            this.routeDate = routeDate;
        }

        public String getRouteId() {
            return routeId;
        }

        public String getRouteName() {
            return routeName;
        }

        public String getWasteType() {
            return wasteType;
        }

        public Number getTotalDistance() {
            return totalDistance;
        }

        public Number getEstimatedDuration() {
            return estimatedDuration;
        }

        public String getStatus() {
            return status;
        }

        public long getRouteDate() {
            return routeDate;
        }
    }
}
