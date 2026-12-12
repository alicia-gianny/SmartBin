
package com.example.smartbin.services;

import com.example.smartbin.models.HomeDashboard;
import com.example.smartbin.models.User;
import com.example.smartbin.repositories.HomeRepository;

import java.util.List;

public class HomeService {

    private final UserService userService;
    private final HomeRepository homeRepository;

    public static final String PROFILE_NOT_FOUND = "PROFILE_NOT_FOUND";
    public static final String ACCOUNT_INACTIVE = "ACCOUNT_INACTIVE";
    public static final String INVALID_ROLE = "INVALID_ROLE";
    public static final String ADMIN_ROLE = "ADMIN_ROLE";
    public static final String DATA_ERROR = "DATA_ERROR";

    public HomeService() {
        userService = new UserService();
        homeRepository = new HomeRepository();
    }

    public interface HomeCallback {
        void onSuccess(HomeDashboard dashboard);
        void onFailure(String errorCode, Exception error);
    }

    public void loadDashboard(String userId, HomeCallback callback) {
        userService.validateUser(userId, new UserService.ValidationCallback() {
                    @Override
                    public void onSuccess(User user) {
                        if ("admin".equals(user.getRole())) {
                            callback.onFailure(ADMIN_ROLE, null);
                            return;
                        }

                        if (!"driver".equals(user.getRole())) {
                            callback.onFailure(INVALID_ROLE, null);
                            return;
                        }
                        loadDriverDashboard(user, callback);
                    }
                    @Override
                    public void onFailure(String errorCode, Exception error) {
                        callback.onFailure(errorCode, error);
                    }
                }
        );
    }

    private void loadDriverDashboard(User user, HomeCallback callback) {
        homeRepository.getDriverRoutes(user.getUid(), new HomeRepository.RoutesCallback() {
                    @Override
                    public void onSuccess(
                            List<HomeDashboard.RouteInfo> routes
                    ) {

                        HomeDashboard.RouteInfo currentRoute = findCurrentRoute(routes);

                        if (currentRoute == null) {
                            HomeDashboard dashboard = new HomeDashboard(user.getFirstName(), null, 0, null);
                            callback.onSuccess(dashboard);
                            return;
                        }
                        loadRouteStatistics(user.getFirstName(), currentRoute, callback);
                    }
                    @Override
                    public void onFailure(Exception error) {
                        callback.onFailure(DATA_ERROR, error);
                    }
                }
        );
    }

    private HomeDashboard.RouteInfo findCurrentRoute(List<HomeDashboard.RouteInfo> routes) {
        HomeDashboard.RouteInfo selectedRoute = null;
        int bestPriority = 0;
        long bestDate = Long.MIN_VALUE;

        for (HomeDashboard.RouteInfo route : routes) {
            int priority = getRoutePriority(route.getStatus());
            if (priority == 0) {
                continue;
            }

            long routeDate = route.getRouteDate();

            if (priority > bestPriority || (priority == bestPriority && routeDate > bestDate)) {
                selectedRoute = route;
                bestPriority = priority;
                bestDate = routeDate;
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

    private void loadRouteStatistics(String firstName, HomeDashboard.RouteInfo route, HomeCallback callback) {

        final Integer[] pendingStops = {null};
        final Integer[] urgentContainers = {null};
        final int[] completedRequests = {0};
        final int totalRequests = route.getWasteType() == null || route.getWasteType().isEmpty() ? 1 : 2;

        homeRepository.getPendingStopsCount(route.getRouteId(), new HomeRepository.CountCallback() {
                    @Override
                    public void onSuccess(int count) {
                        pendingStops[0] = count;
                        finishRequest();
                    }
                    @Override
                    public void onFailure(Exception error) {
                        callback.onFailure(DATA_ERROR, error);
                    }
                    private void finishRequest() {
                        completedRequests[0]++;
                        checkAllRequestsCompleted();
                    }
                    private void checkAllRequestsCompleted() {
                        if (completedRequests[0] == totalRequests) {
                            returnDashboard();
                        }
                    }
                    private void returnDashboard() {
                        HomeDashboard dashboard = new HomeDashboard(firstName, route, pendingStops[0], urgentContainers[0]);
                        callback.onSuccess(dashboard);
                    }
                }
        );

        if (totalRequests == 2) {
            homeRepository.getUrgentContainersCount(route.getWasteType(), new HomeRepository.CountCallback() {
                        @Override
                        public void onSuccess(int count) {
                            urgentContainers[0] = count;
                            finishRequest();
                        }

                        @Override
                        public void onFailure(Exception error) {
                            callback.onFailure(DATA_ERROR, error);
                        }

                        private void finishRequest() {
                            completedRequests[0]++;
                            checkAllRequestsCompleted();
                        }

                        private void checkAllRequestsCompleted() {
                            if (completedRequests[0] == totalRequests) {
                                returnDashboard();
                            }
                        }

                        private void returnDashboard() {
                            HomeDashboard dashboard = new HomeDashboard(
                                    firstName,
                                    route,
                                    pendingStops[0],
                                    urgentContainers[0]
                            );

                            callback.onSuccess(dashboard);
                        }
                    }
            );
        }
    }
}
