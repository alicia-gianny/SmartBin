package com.example.smartbin.services;

import com.google.firebase.functions.FirebaseFunctions;
import java.util.HashMap;
import java.util.Map;

public class RouteOptimizationService {
    private static final String FUNCTION_REGION = "europe-west1";
    private static final String FUNCTION_NAME = "generateOptimizedRoute";
    private final FirebaseFunctions functions;

    public interface OptimizationCallback {
        void onSuccess();
        void onFailure(Exception error);
    }

    public RouteOptimizationService() {
        functions = FirebaseFunctions.getInstance(FUNCTION_REGION);
    }

    public void generateOptimizedRoute(String wasteType, OptimizationCallback callback) {
        if (wasteType == null || wasteType.trim().isEmpty()) {
            callback.onFailure(new IllegalArgumentException("Waste type is required."));
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("wasteType", wasteType);

        functions
                .getHttpsCallable(FUNCTION_NAME)
                .call(data)
                .addOnSuccessListener(result -> callback.onSuccess())
                .addOnFailureListener(callback::onFailure);
    }
}