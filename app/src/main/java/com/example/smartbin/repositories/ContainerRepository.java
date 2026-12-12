package com.example.smartbin.repositories;

import com.example.smartbin.models.Container;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ContainerRepository {

    private final FirebaseFirestore db;
    public ContainerRepository() {
        db = FirebaseFirestore.getInstance();
    }

    public interface OnContainersLoadedListener {
        void onSuccess(List<Container> containers);
        void onFailure(Exception error);
    }

    public void loadActiveContainers(OnContainersLoadedListener listener) {
        db.collection("containers")
                .whereEqualTo("active", true)
                .get()
                .addOnSuccessListener(snapshot -> {

                    List<Container> containers = new ArrayList<>();

                    for (QueryDocumentSnapshot document : snapshot) {
                        Number fillLevel = getNumber(document, "fillLevel");
                        Number latitude = getNumber(document, "latitude");
                        Number longitude = getNumber(document, "longitude");

                        String containerCode = document.getString("containerCode");

                        if (containerCode == null) {
                            containerCode = document.getId();
                        }

                        Container container = new Container(document.getId(), containerCode,
                                document.getString("wasteType"), document.getString("address"), fillLevel,
                                latitude != null ? latitude.doubleValue() : null,
                                longitude != null ? longitude.doubleValue() : null,
                                Boolean.TRUE.equals(document.getBoolean("active")),
                                document.getTimestamp("lastSensorUpdate")
                        );
                        containers.add(container);
                    }

                    Collections.sort(
                        containers, (first, second) ->
                                first.getContainerCode().compareToIgnoreCase(second.getContainerCode())
                    );
                    listener.onSuccess(containers);
                })
                .addOnFailureListener(listener::onFailure);
    }
    private Number getNumber(QueryDocumentSnapshot document, String field) {
        Object value = document.get(field);
        if (value instanceof Number) {
            return (Number) value;
        }
        return null;
    }
}
