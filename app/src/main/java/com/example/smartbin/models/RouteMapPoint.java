
package com.example.smartbin.models;

import com.google.android.gms.maps.model.LatLng;

public class RouteMapPoint {
    private final int sequence;
    private final LatLng position;
    private final String title;
    private final String snippet;

    public RouteMapPoint(int sequence, LatLng position, String title, String snippet) {
        this.sequence = sequence;
        this.position = position;
        this.title = title;
        this.snippet = snippet;
    }

    public int getSequence() {
        return sequence;
    }

    public LatLng getPosition() {
        return position;
    }

    public String getTitle() {
        return title;
    }

    public String getSnippet() {
        return snippet;
    }
}
