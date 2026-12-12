package com.example.smartbin.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.smartbin.R;
import com.example.smartbin.models.HistoryRoute;
import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter {
    private final Context context;
    private final LinearLayout historyRoutesLayout;

    public HistoryAdapter(Context context, LinearLayout historyRoutesLayout) {
        this.context = context;
        this.historyRoutesLayout = historyRoutesLayout;
    }

    public void displayHistory(List<HistoryRoute> historyRoutes) {
        historyRoutesLayout.removeAllViews();
        for (HistoryRoute route : historyRoutes) {
            addHistoryCard(route);
        }
    }
    private void addHistoryCard(HistoryRoute route) {
        String routeName = route.getRouteName();
        if (routeName == null || routeName.trim().isEmpty()) {
            routeName = context.getString(
                    R.string.home_route_fallback,
                    route.getRouteId()
            );
        }

        boolean completed = route.isCompleted();
        String wasteType = getWasteTypeName(route.getWasteType());
        Number distance = route.getTotalDistance();
        Number stopCount = route.getStopCount();

        LinearLayout card = new LinearLayout(context);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundResource(R.drawable.background_register_card);
        card.setElevation(dp(2));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(context);

        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView nameText = createTextView(
                routeName, 15, true, Color.parseColor("#2C3728")
        );

        header.addView(
                nameText,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1)
        );

        TextView statusText = createTextView(
                context.getString(
                        completed
                                ? R.string.route_status_completed
                                : R.string.route_status_cancelled
                ), 11, true, Color.parseColor(completed ? "#475841" : "#A94442")
        );
        header.addView(statusText);
        card.addView(header);

        TextView typeText = createTextView(wasteType, 13, false, Color.parseColor("#667064"));
        LinearLayout.LayoutParams typeParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        typeParams.topMargin = dp(7);
        card.addView(typeText, typeParams);

        String distanceText = distance != null
                ? String.format(
                Locale.getDefault(),
                "%.1f km",
                distance.doubleValue() / 1000.0
        )
                : "—";

        String stopsText = stopCount != null
                ? String.valueOf(stopCount.intValue())
                : "—";

        TextView metricsText = createTextView(
                context.getString(R.string.history_metrics_format, distanceText, stopsText),
                13, true, Color.parseColor("#2C3728")
        );

        LinearLayout.LayoutParams metricsParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        metricsParams.topMargin = dp(12);
        card.addView(metricsText, metricsParams);

        TextView createdText = createTextView(
                context.getString(R.string.history_created_format, formatTimestamp(route.getDate())),
                12, false, Color.parseColor("#667064")
        );

        LinearLayout.LayoutParams createdParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        createdParams.topMargin = dp(8);
        card.addView(createdText, createdParams);

        int eventLabel = completed
                ? R.string.history_completed_format
                : R.string.history_cancelled_format;

        TextView eventText = createTextView(
                context.getString(eventLabel, formatTimestamp(route.getEventDate())),
                12, true, Color.parseColor(completed ? "#475841" : "#A94442")
        );

        LinearLayout.LayoutParams eventParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        eventParams.topMargin = dp(5);
        card.addView(eventText, eventParams);
        historyRoutesLayout.addView(card);
    }

    private String formatTimestamp(Timestamp timestamp) {

        if (timestamp == null) {
            return context.getString(R.string.history_date_unavailable);
        }

        SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        return formatter.format(timestamp.toDate());
    }

    private String getWasteTypeName(String wasteType) {

        if (wasteType == null) {
            return context.getString(R.string.waste_type_unknown);
        }

        switch (wasteType) {
            case "PAPER_CARTON":
                return context.getString(R.string.waste_type_paper);
            case "LIGHT_PACKAGING":
                return context.getString(R.string.waste_type_packaging);
            case "GLASS":
                return context.getString(R.string.waste_type_glass);
            case "BIOWASTE":
                return context.getString(R.string.waste_type_biowaste);
            case "RESIDUAL":
                return context.getString(R.string.waste_type_residual);
            default:
                return wasteType;
        }
    }

    private TextView createTextView(String text, int size, boolean bold, int color) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }

        return view;
    }
    private int dp(int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density);
    }
}