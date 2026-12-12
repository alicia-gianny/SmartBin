package com.example.smartbin.repositories;

import com.example.smartbin.models.Container;
import com.example.smartbin.models.Route;
import com.example.smartbin.models.RouteStop;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

public class RouteRepository {

    private final FirebaseFirestore db;

    public RouteRepository() {
        db = FirebaseFirestore.getInstance();
    }

    public interface DataCallback<T> {
        void onSuccess(T result);
        void onFailure(Exception error);
    }

    public void getDriverRoutes(String driverId, DataCallback<List<Route>> callback) {

        db.collection("routes")
                .whereEqualTo("driverId", driverId)
                .get()
                .addOnSuccessListener(snapshot -> {

                    List<Route> routes = new ArrayList<>();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        routes.add(mapRoute(document));
                    }

                    callback.onSuccess(routes);
                })
                .addOnFailureListener(callback::onFailure);
    }

    public void getRouteStops(String routeId, DataCallback<List<RouteStop>> callback) {
        db.collection("routes")
                .document(routeId)
                .collection("stops")
                .orderBy("sequence", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(snapshot -> {

                    List<RouteStop> stops = new ArrayList<>();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        stops.add(mapRouteStop(document));
                    }

                    callback.onSuccess(stops);
                })
                .addOnFailureListener(callback::onFailure);
    }

    public void getContainer(String containerId, DataCallback<Container> callback) {
        db.collection("containers")
                .document(containerId)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        callback.onSuccess(null);
                        return;
                    }

                    callback.onSuccess(mapContainer(document));
                })
                .addOnFailureListener(callback::onFailure);
    }

    public void getContainersByWasteType(String wasteType, DataCallback<List<Container>> callback) {
        db.collection("containers")
                .whereEqualTo("wasteType", wasteType)
                .get()
                .addOnSuccessListener(snapshot -> {

                    List<Container> containers = new ArrayList<>();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        containers.add(mapContainer(document));
                    }

                    callback.onSuccess(containers);
                })
                .addOnFailureListener(callback::onFailure);
    }

    private Route mapRoute(DocumentSnapshot document) {

        Timestamp timestamp = document.getTimestamp("date");

        long routeDate = timestamp != null
                ? timestamp.toDate().getTime()
                : 0L;

        return new Route(
                document.getId(),
                document.getString("routeName"),
                document.getString("driverId"),
                document.getString("wasteType"),
                document.getString("status"),
                routeDate,
                getNumber(document, "totalDistance"),
                getNumber(document, "estimatedDuration"),
                document.getString("encodedPolyline"),
                document.getString("depotName"),
                getDouble(document, "depotLatitude"),
                getDouble(document, "depotLongitude")
        );
    }


    private RouteStop mapRouteStop(DocumentSnapshot document) {

        Number sequence = getNumber(document, "sequence");

        return new RouteStop(
                document.getId(),
                sequence != null ? sequence.intValue() : 0,
                document.getString("containerId"),
                document.getString("containerCode"),
                document.getString("address"),
                getDouble(document, "latitude"),
                getDouble(document, "longitude"),
                getNumber(document, "fillLevelAtPlanning"),
                document.getString("status"),
                document.getString("priority"),
                null
        );
    }


    private Container mapContainer(DocumentSnapshot document) {

        return new Container(
                document.getId(),
                document.getString("containerCode"),
                document.getString("wasteType"),
                document.getString("address"),
                getNumber(document, "fillLevel"),
                getDouble(document, "latitude"),
                getDouble(document, "longitude"),
                Boolean.TRUE.equals(document.getBoolean("active"))
        );
    }

    private Number getNumber(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        if (value instanceof Number) {
            return (Number) value;
        }
        return null;
    }

    private Double getDouble(DocumentSnapshot document, String field) {
        Number value = getNumber(document, field);
        return value != null ? value.doubleValue() : null;
    }
}
