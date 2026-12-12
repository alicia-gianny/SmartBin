package com.example.smartbin.services;

import com.google.firebase.functions.FirebaseFunctions;
import java.util.HashMap;
import java.util.Map;

public class SimulationService {

    private static final String FUNCTION_REGION = "europe-west1";
    private static final String FUNCTION_NAME = "simulateSensorReadings";
    private final FirebaseFunctions functions;

    public SimulationService() {
        functions = FirebaseFunctions.getInstance(FUNCTION_REGION);
    }

    public interface OnSimulationActionListener {
        void onSuccess(int updatedCount);
        void onFailure(Exception error);
    }

    public void executeAction(String action, OnSimulationActionListener listener) {
        Map<String, Object> data = new HashMap<>();
        data.put("action", action);

        functions.getHttpsCallable(FUNCTION_NAME)
                .call(data)
                .addOnSuccessListener(result -> {

                    int updatedCount = 0;
                    Object response = result.getData();

                    if (response instanceof Map) {
                        Object count = ((Map<?, ?>) response).get("updatedCount");
                        if (count instanceof Number) {
                            updatedCount = ((Number) count).intValue();
                        }
                    }
                    listener.onSuccess(updatedCount);
                })
                .addOnFailureListener(listener::onFailure);
    }
}
