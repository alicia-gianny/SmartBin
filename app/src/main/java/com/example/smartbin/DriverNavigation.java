
package com.example.smartbin;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class DriverNavigation {

    private static final int ACTIVE_COLOR =
            Color.parseColor("#475841");

    private static final int INACTIVE_COLOR =
            Color.parseColor("#667064");

    private DriverNavigation() {
    }

    public static void setup(
            AppCompatActivity activity,
            int selectedItemId) {

        setupItem(
                activity,
                R.id.NavHome,
                R.id.NavHomeIcon,
                R.id.NavHomeLabel,
                selectedItemId == R.id.NavHome
        );

        setupItem(
                activity,
                R.id.NavRoute,
                R.id.NavRouteIcon,
                R.id.NavRouteLabel,
                selectedItemId == R.id.NavRoute
        );

        setupItem(
                activity,
                R.id.NavContainers,
                R.id.NavContainersIcon,
                R.id.NavContainersLabel,
                selectedItemId == R.id.NavContainers
        );

        setupItem(
                activity,
                R.id.NavHistory,
                R.id.NavHistoryIcon,
                R.id.NavHistoryLabel,
                selectedItemId == R.id.NavHistory
        );

        activity.findViewById(R.id.NavHome).setOnClickListener(
                v -> navigate(activity, HomeActivity.class)
        );

        activity.findViewById(R.id.NavRoute).setOnClickListener(
                v -> navigate(activity, RouteActivity.class)
        );

        activity.findViewById(R.id.NavContainers).setOnClickListener(
                v -> navigate(activity, ContainersActivity.class)
        );

        activity.findViewById(R.id.NavHistory).setOnClickListener(
                v -> navigate(activity, HistoryActivity.class)
        );
    }

    private static void setupItem(
            AppCompatActivity activity,
            int itemId,
            int iconId,
            int labelId,
            boolean selected) {

        LinearLayout item = activity.findViewById(itemId);
        ImageView icon = activity.findViewById(iconId);
        TextView label = activity.findViewById(labelId);

        item.setSelected(selected);

        int color = selected ? ACTIVE_COLOR : INACTIVE_COLOR;

        icon.setColorFilter(color);
        label.setTextColor(color);

        label.setTypeface(
                null,
                selected ? Typeface.BOLD : Typeface.NORMAL
        );
    }

    private static void navigate(
            AppCompatActivity activity,
            Class<?> destination) {

        if (activity.getClass().equals(destination)) {
            return;
        }

        Intent intent = new Intent(activity, destination);

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        activity.startActivity(intent);
        activity.overridePendingTransition(0, 0);
    }
}
