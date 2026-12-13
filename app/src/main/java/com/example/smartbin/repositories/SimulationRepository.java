package com.example.smartbin.repositories;

import com.example.smartbin.models.SimulationContainer;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SimulationRepository {

    private final FirebaseFirestore db;

    public SimulationRepository() {
        db = FirebaseFirestore.getInstance();
    }

    public interface OnContainersLoadedListener {
        void onSuccess(List<SimulationContainer> containers);
        void onFailure(Exception error);
    }

    public void loadSimulationContainers(OnContainersLoadedListener listener) {
        db.collection("containers")
                .whereEqualTo("isSimulation", true)
                .whereEqualTo("active", true)
                .get()
                .addOnSuccessListener(snapshot -> {

                    List<SimulationContainer> containers = new ArrayList<>();

                    for (QueryDocumentSnapshot document : snapshot) {
                        containers.add(
                                SimulationContainer.fromDocument(document)
                        );
                    }

                    Collections.sort(
                            containers,
                            (first, second) ->
                                    first.getContainerCode().compareToIgnoreCase(
                                            second.getContainerCode()
                                    )
                    );

                    listener.onSuccess(containers);
                })
                .addOnFailureListener(listener::onFailure);
    }
}
