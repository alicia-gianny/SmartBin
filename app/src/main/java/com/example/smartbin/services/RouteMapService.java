package com.example.smartbin.services;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import android.widget.FrameLayout;

import com.example.smartbin.models.RouteMapPoint;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;

import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;

import java.util.ArrayList;
import java.util.List;

public class RouteMapService {

    private final Context context;

    public RouteMapService(Context context) {
        this.context = context.getApplicationContext();
    }

    public void drawRoute(GoogleMap googleMap, FrameLayout mapContainer, String encodedPolyline,
                          LatLng depotPosition, String depotName, List<RouteMapPoint> routeMapPoints) {
        if (googleMap == null || mapContainer == null) {
            return;
        }

        googleMap.clear();

        List<LatLng> routePath = decodePolyline(encodedPolyline);
        List<LatLng> pathToDraw = new ArrayList<>();

        if (routePath.size() > 1) {

            pathToDraw.addAll(routePath);

        } else {

            if (depotPosition != null) {
                pathToDraw.add(depotPosition);
            }

            for (RouteMapPoint point : routeMapPoints) {
                pathToDraw.add(point.getPosition());
            }

            if (depotPosition != null) {
                pathToDraw.add(depotPosition);
            }
        }

        drawRouteLines(googleMap, pathToDraw);

        LatLngBounds.Builder boundsBuilder = new LatLngBounds.Builder();
        int boundsCount = 0;

        for (LatLng point : pathToDraw) {
            boundsBuilder.include(point);
            boundsCount++;
        }

        drawDepotMarker(
                googleMap,
                depotPosition,
                depotName,
                boundsBuilder
        );

        if (depotPosition != null) {
            boundsCount++;
        }

        for (RouteMapPoint point : routeMapPoints) {

            googleMap.addMarker(
                    new MarkerOptions()
                            .position(point.getPosition())
                            .title(point.getTitle())
                            .snippet(point.getSnippet())
                            .icon(createNumberedMarker(point.getSequence()))
                            .anchor(0.5f, 0.5f)
            );

            boundsBuilder.include(point.getPosition());
            boundsCount++;
        }

        adjustCamera(
                googleMap,
                mapContainer,
                boundsBuilder,
                boundsCount,
                pathToDraw,
                depotPosition
        );
    }

    private void drawRouteLines(
            GoogleMap googleMap,
            List<LatLng> path
    ) {

        if (path.size() <= 1) {
            return;
        }

        PolylineOptions routeOutline = new PolylineOptions()
                .addAll(path)
                .width(dp(10))
                .color(Color.WHITE)
                .geodesic(false)
                .zIndex(1f);

        googleMap.addPolyline(routeOutline);

        PolylineOptions routeLine = new PolylineOptions()
                .addAll(path)
                .width(dp(7))
                .color(Color.parseColor("#475841"))
                .geodesic(false)
                .zIndex(2f);

        googleMap.addPolyline(routeLine);
    }

    private void drawDepotMarker(
            GoogleMap googleMap,
            LatLng depotPosition,
            String depotName,
            LatLngBounds.Builder boundsBuilder
    ) {

        if (depotPosition == null) {
            return;
        }

        String title = depotName != null
                ? depotName
                : "Collection depot";

        googleMap.addMarker(
                new MarkerOptions()
                        .position(depotPosition)
                        .title(title)
                        .icon(BitmapDescriptorFactory.defaultMarker(
                                BitmapDescriptorFactory.HUE_AZURE
                        ))
        );

        boundsBuilder.include(depotPosition);
    }

    private void adjustCamera(
            GoogleMap googleMap,
            FrameLayout mapContainer,
            LatLngBounds.Builder boundsBuilder,
            int boundsCount,
            List<LatLng> path,
            LatLng depotPosition
    ) {

        if (boundsCount > 1) {

            LatLngBounds bounds = boundsBuilder.build();

            mapContainer.post(() -> {

                if (mapContainer.getWidth() > 0
                        && mapContainer.getHeight() > 0) {

                    googleMap.animateCamera(
                            CameraUpdateFactory.newLatLngBounds(
                                    bounds,
                                    dp(50)
                            )
                    );
                }
            });

        } else if (boundsCount == 1) {

            LatLng onlyPoint = path.isEmpty()
                    ? depotPosition
                    : path.get(0);

            if (onlyPoint != null) {

                mapContainer.post(() ->
                        googleMap.animateCamera(
                                CameraUpdateFactory.newLatLngZoom(
                                        onlyPoint,
                                        15f
                                )
                        )
                );
            }
        }
    }

    private List<LatLng> decodePolyline(String encoded) {

        List<LatLng> decodedPoints = new ArrayList<>();

        if (encoded == null || encoded.isEmpty()) {
            return decodedPoints;
        }

        int index = 0;
        int length = encoded.length();

        int latitude = 0;
        int longitude = 0;

        while (index < length) {

            int result = 0;
            int shift = 0;
            int value;

            do {

                if (index >= length) {
                    return new ArrayList<>();
                }

                value = encoded.charAt(index++) - 63;

                if (value < 0 || value > 63 || shift > 30) {
                    return new ArrayList<>();
                }

                result |= (value & 0x1f) << shift;
                shift += 5;

            } while (value >= 0x20);

            int deltaLatitude = (result & 1) != 0
                    ? ~(result >> 1)
                    : (result >> 1);

            latitude += deltaLatitude;

            result = 0;
            shift = 0;

            do {

                if (index >= length) {
                    return new ArrayList<>();
                }

                value = encoded.charAt(index++) - 63;

                if (value < 0 || value > 63 || shift > 30) {
                    return new ArrayList<>();
                }

                result |= (value & 0x1f) << shift;
                shift += 5;

            } while (value >= 0x20);

            int deltaLongitude = (result & 1) != 0
                    ? ~(result >> 1)
                    : (result >> 1);

            longitude += deltaLongitude;

            double latitudeValue = latitude / 1E5;
            double longitudeValue = longitude / 1E5;

            if (!isValidCoordinate(latitudeValue, longitudeValue)) {
                return new ArrayList<>();
            }

            decodedPoints.add(
                    new LatLng(latitudeValue, longitudeValue)
            );
        }

        return decodedPoints;
    }

    private boolean isValidCoordinate(double latitude, double longitude) {

        return !Double.isNaN(latitude)
                && !Double.isNaN(longitude)
                && !Double.isInfinite(latitude)
                && !Double.isInfinite(longitude)
                && latitude >= -90
                && latitude <= 90
                && longitude >= -180
                && longitude <= 180;
    }

    private Bitmap createNumberedMarkerBitmap(int number) {

        int size = dp(44);

        Bitmap bitmap = Bitmap.createBitmap(
                size,
                size,
                Bitmap.Config.ARGB_8888
        );

        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float center = size / 2f;
        float radius = size * 0.43f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#B83B32"));

        canvas.drawCircle(center, center, radius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2));
        paint.setColor(Color.WHITE);

        canvas.drawCircle(center, center, radius, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setTypeface(android.graphics.Typeface.create(
                android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD
        ));

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(number >= 10 ? size * 0.31f : size * 0.42f);

        Paint.FontMetrics metrics = paint.getFontMetrics();

        float baseline = center - (metrics.ascent + metrics.descent) / 2f;

        canvas.drawText(String.valueOf(number), center, baseline, paint);

        return bitmap;
    }

    private com.google.android.gms.maps.model.BitmapDescriptor createNumberedMarker(int number) {

        return BitmapDescriptorFactory.fromBitmap(
                createNumberedMarkerBitmap(number)
        );
    }

    public void clearMap(GoogleMap googleMap) {

        if (googleMap != null) {
            googleMap.clear();
        }
    }

    private int dp(int value) {

        return (int) (
                value * context.getResources().getDisplayMetrics().density
        );
    }
}
