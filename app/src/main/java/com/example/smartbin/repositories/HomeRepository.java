
package com.example.smartbin.repositories;

import com.example.smartbin.models.HomeDashboard;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class HomeRepository {
    private final FirebaseFirestore db;

    public HomeRepository() {
        db = FirebaseFirestore.getInstance();
    }

    public interface RoutesCallback {
        void onSuccess(List<HomeDashboard.RouteInfo> routes);
        void onFailure(Exception error);
    }

    public interface CountCallback {
        void onSuccess(int count);
        void onFailure(Exception error);
    }
    public void getDriverRoutes(String userId, RoutesCallback callback) {

        db.collection("routes")
                .whereEqualTo("driverId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {

                    List<HomeDashboard.RouteInfo> routes = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        Timestamp timestamp = document.getTimestamp("date");
                        long routeDate = timestamp != null
                                ? timestamp.toDate().getTime()
                                : 0L;
                        HomeDashboard.RouteInfo route =
                                new HomeDashboard.RouteInfo(
                                        document.getId(),
                                        document.getString("routeName"),
                                        document.getString("wasteType"),
                                        getNumber(document, "totalDistance"),
                                        getNumber(document, "estimatedDuration"),
                                        document.getString("status"),
                                        routeDate
                                );

                        routes.add(route);
                    }
                    callback.onSuccess(routes);
                })
                .addOnFailureListener(callback::onFailure);
    }

    public void getPendingStopsCount(String routeId, CountCallback callback) {
        db.collection("routes")
                .document(routeId)
                .collection("stops")
                .whereEqualTo("status", "PENDING")
                .get()
                .addOnSuccessListener(snapshot ->
                        callback.onSuccess(snapshot.size())
                )
                .addOnFailureListener(callback::onFailure);
    }

    public void getUrgentContainersCount(String wasteType, CountCallback callback) {
        db.collection("containers")
                .whereEqualTo("wasteType", wasteType)
                .get()
                .addOnSuccessListener(snapshot -> {

                    int urgentCount = 0;

                    for (DocumentSnapshot document : snapshot.getDocuments()) {

                        Boolean active = document.getBoolean("active");
                        Number fillLevel = getNumber(document, "fillLevel");

                        if (Boolean.TRUE.equals(active)
                                && fillLevel != null
                                && fillLevel.intValue() >= 65) {

                            urgentCount++;
                        }
                    }

                    callback.onSuccess(urgentCount);
                })
                .addOnFailureListener(callback::onFailure);
    }

    private Number getNumber(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        if (value instanceof Number) {
            return (Number) value;
        }
        return null;
    }
}
