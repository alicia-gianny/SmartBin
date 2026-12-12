
package com.example.smartbin.models;

import java.util.ArrayList;
import java.util.List;

public class RouteDashboard {
    private final Route currentRoute;
    private final List<RouteStop> stops;

    public RouteDashboard(Route currentRoute, List<RouteStop> stops) {
        this.currentRoute = currentRoute;
        this.stops = stops != null
                ? stops
                : new ArrayList<>();
    }

    public Route getCurrentRoute() {
        return currentRoute;
    }

    public List<RouteStop> getStops() {
        return stops;
    }

    public boolean hasRoute() {
        return currentRoute != null;
    }

    public boolean hasPendingStops() {
        for (RouteStop stop : stops) {
            if ("PENDING".equals(stop.getStatus())) {
                return true;
            }
        }
        return false;
    }

    public boolean areAllStopsResolved() {

        if (stops.isEmpty()) {
            return false;
        }

        for (RouteStop stop : stops) {
            String status = stop.getStatus();
            if (!"COLLECTED".equals(status)
                    && !"INCIDENT".equals(status)) {
                return false;
            }
        }
        return true;
    }

    public int getPendingStopsCount() {

        int count = 0;
        for (RouteStop stop : stops) {
            if ("PENDING".equals(stop.getStatus())) {
                count++;
            }
        }

        return count;
    }

    public int getTotalStopsCount() {
        return stops.size();
    }
}
