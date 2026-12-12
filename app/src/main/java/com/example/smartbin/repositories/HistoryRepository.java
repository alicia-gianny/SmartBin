package com.example.smartbin.repositories;

import com.example.smartbin.models.HistoryRoute;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HistoryRepository {
    private final FirebaseFirestore db;

    public HistoryRepository() {
        db = FirebaseFirestore.getInstance();
    }
    public interface OnHistoryLoadedListener {
        void onSuccess(List<HistoryRoute> historyRoutes);
        void onFailure(Exception error);
    }
    public void loadDriverHistory(String driverId, OnHistoryLoadedListener listener) {
        db.collection("routes")
                .whereEqualTo("driverId", driverId)
                .get()
                .addOnSuccessListener(snapshot -> {

                    List<HistoryRoute> historyRoutes = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String status = document.getString("status");
                        if (!"COMPLETED".equals(status)
                                && !"CANCELLED".equals(status)) {
                            continue;
                        }
                        HistoryRoute route = createHistoryRoute(document);
                        historyRoutes.add(route);
                    }

                    Collections.sort(
                            historyRoutes,
                            (first, second) -> Long.compare(second.getHistoryDate(), first.getHistoryDate()));
                    listener.onSuccess(historyRoutes);
                })
                .addOnFailureListener(listener::onFailure);
    }
    private HistoryRoute createHistoryRoute(DocumentSnapshot document) {
        return new HistoryRoute(document.getId(), document.getString("routeName"),
                document.getString("status"), document.getString("wasteType"),
                getNumber(document, "totalDistance"), getNumber(document, "stopCount"),
                document.getTimestamp("date"), document.getTimestamp("completedAt"),
                document.getTimestamp("cancelledAt")
        );
    }
    private Number getNumber(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        return value instanceof Number
                ? (Number) value
                : null;
    }
}