
package com.example.smartbin.services;

import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.HttpsCallableResult;

import java.util.HashMap;
import java.util.Map;

public class RouteExecutionService {

    private static final String FUNCTION_NAME = "processRouteExecution";
    private static final String ACTION_START = "START";
    private static final String ACTION_COLLECTED = "COLLECTED";
    private static final String ACTION_INCIDENT = "INCIDENT";
    private static final String ACTION_COMPLETE = "COMPLETE";
    private static final String ACTION_CANCEL = "CANCEL";

    private final FirebaseFunctions functions;

    public interface ExecutionCallback {
        void onSuccess(Map<String, Object> result);
        void onFailure(Exception error);
    }

    public RouteExecutionService() {
        functions = FirebaseFunctions.getInstance("europe-west1");
    }

    public void startRoute(String routeId, ExecutionCallback callback) {
        executeAction(routeId, ACTION_START, callback);
    }

    public void collectNextStop(String routeId, ExecutionCallback callback) {
        executeAction(routeId, ACTION_COLLECTED, callback);
    }

    public void recordIncident(String routeId, ExecutionCallback callback) {
        executeAction(routeId, ACTION_INCIDENT, callback);
    }

    public void completeRoute(String routeId, ExecutionCallback callback) {
        executeAction(routeId, ACTION_COMPLETE, callback);
    }

    public void cancelRoute(String routeId, ExecutionCallback callback) {
        executeAction(routeId, ACTION_CANCEL, callback);
    }

    private void executeAction(String routeId, String action, ExecutionCallback callback) {
        if (routeId == null || routeId.trim().isEmpty()) {
            callback.onFailure(new IllegalArgumentException("Invalid route ID."));
            return;
        }

        if (callback == null) {
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("routeId", routeId);
        data.put("action", action);

        functions.getHttpsCallable(FUNCTION_NAME)
                .call(data)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Exception error = task.getException();
                        callback.onFailure(
                                error != null
                                        ? error
                                        : new Exception("Route execution failed.")
                        );
                        return;
                    }

                    HttpsCallableResult callableResult = task.getResult();
                    Object response = callableResult.getData();

                    if (response instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> result =
                                (Map<String, Object>) response;
                        callback.onSuccess(result);

                    } else {
                        callback.onFailure(
                                new Exception("Invalid response from server.")
                        );
                    }
                });
    }
}
