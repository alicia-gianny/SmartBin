
package com.example.smartbin.services;

import com.example.smartbin.models.Container;
import com.example.smartbin.models.Route;
import com.example.smartbin.models.RouteDashboard;
import com.example.smartbin.models.RouteStop;
import com.example.smartbin.repositories.RouteRepository;

import java.util.ArrayList;
import java.util.List;

public class RouteService {
    private final RouteRepository routeRepository;
    public static final String DATA_ERROR = "DATA_ERROR";

    public RouteService() {
        routeRepository = new RouteRepository();
    }

    public interface RouteCallback {
        void onSuccess(RouteDashboard dashboard);
        void onFailure(String errorCode, Exception error);
    }

    public void loadCurrentRoute(String driverId, RouteCallback callback) {
        routeRepository.getDriverRoutes(driverId, new RouteRepository.DataCallback<List<Route>>() {
                    @Override
                    public void onSuccess(List<Route> routes) {
                        Route currentRoute = findCurrentRoute(routes);
                        if (currentRoute == null) {
                            callback.onSuccess(
                                    new RouteDashboard(null, new ArrayList<>())
                            );
                            return;
                        }
                        loadRouteStops(currentRoute, callback);
                    }

                    @Override
                    public void onFailure(Exception error) {
                        callback.onFailure(DATA_ERROR, error);
                    }
                }
        );
    }

    private Route findCurrentRoute(List<Route> routes) {
        Route selectedRoute = null;
        int bestPriority = 0;
        long newestDate = Long.MIN_VALUE;

        for (Route route : routes) {
            int priority = getRoutePriority(route.getStatus());
            if (priority == 0) {
                continue;
            }

            long routeDate = route.getDate();

            if (priority > bestPriority || (priority == bestPriority && routeDate > newestDate)) {
                selectedRoute = route;
                bestPriority = priority;
                newestDate = routeDate;
            }
        }
        return selectedRoute;
    }

    private int getRoutePriority(String status) {
        if ("IN_PROGRESS".equals(status)) {
            return 2;
        }
        if ("PLANNED".equals(status)) {
            return 1;
        }

        return 0;
    }

    private void loadRouteStops(Route route, RouteCallback callback) {

        routeRepository.getRouteStops(route.getRouteId(), new RouteRepository.DataCallback<List<RouteStop>>() {
                    @Override
                    public void onSuccess(List<RouteStop> stops) {
                        loadStopContainers(route, stops, 0, callback);
                    }

                    @Override
                    public void onFailure(Exception error) {
                        callback.onFailure(DATA_ERROR, error);
                    }
                }
        );
    }

    private void loadStopContainers(Route route, List<RouteStop> stops, int index, RouteCallback callback) {
        if (index >= stops.size()) {
            callback.onSuccess(new RouteDashboard(route, stops));
            return;
        }

        RouteStop stop = stops.get(index);
        String containerId = stop.getContainerId();

        if (containerId == null || containerId.trim().isEmpty()) {
            loadStopContainers(route, stops, index + 1, callback);
            return;
        }

        routeRepository.getContainer(containerId, new RouteRepository.DataCallback<Container>() {
                    @Override
                    public void onSuccess(Container container) {
                        stops.set(index, createStopWithContainer(stop, container));
                        loadStopContainers(route, stops, index + 1, callback);
                    }

                    @Override
                    public void onFailure(Exception error) {
                        loadStopContainers(route, stops, index + 1, callback);
                    }
                }
        );
    }

    private RouteStop createStopWithContainer(RouteStop stop, Container container) {
        return new RouteStop(
                stop.getStopId(),
                stop.getSequence(),
                stop.getContainerId(),
                stop.getContainerCode(),
                stop.getAddress(),
                stop.getLatitude(),
                stop.getLongitude(),
                stop.getFillLevelAtPlanning(),
                stop.getStatus(),
                stop.getPriority(),
                container
        );
    }
}
