package com.example.smartbin.adapters;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.smartbin.R;
import com.example.smartbin.models.SimulationContainer;
import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SimulationAdapter {

    private final android.content.Context context;
    private final LinearLayout containersLayout;

    public SimulationAdapter(
            android.content.Context context,
            LinearLayout containersLayout
    ) {
        this.context = context;
        this.containersLayout = containersLayout;
    }

    public void displayContainers(List<SimulationContainer> containers) {

        containersLayout.removeAllViews();

        for (SimulationContainer container : containers) {
            addContainerCard(container);
        }
    }

    private void addContainerCard(SimulationContainer container) {

        int fillLevel = container.getFillLevel();

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(
                ContextCompat.getDrawable(context, R.drawable.background_register_card)
        );

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView codeText = createTextView(
                container.getContainerCode(),
                16,
                true,
                Color.BLACK
        );

        header.addView(codeText);

        TextView priorityText = createTextView(
                getPriorityName(fillLevel),
                12,
                true,
                getPriorityColor(fillLevel)
        );

        LinearLayout.LayoutParams priorityParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
        priorityParams.setMargins(dp(12), 0, 0, 0);
        priorityText.setLayoutParams(priorityParams);

        header.addView(priorityText);

        card.addView(header);

        TextView wasteTypeText = createTextView(
                getWasteTypeName(container.getWasteType()),
                13,
                false,
                Color.DKGRAY
        );

        LinearLayout.LayoutParams wasteParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
        wasteParams.topMargin = dp(8);
        wasteTypeText.setLayoutParams(wasteParams);

        card.addView(wasteTypeText);

        TextView fillText = createTextView(context.getString(R.string.simulation_fill_format, fillLevel),
                13, true, Color.BLACK);

        LinearLayout.LayoutParams fillParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
        fillParams.topMargin = dp(10);
        fillText.setLayoutParams(fillParams);

        card.addView(fillText);

        ProgressBar progressBar = new ProgressBar(
                context,
                null,
                android.R.attr.progressBarStyleHorizontal
        );

        progressBar.setMax(100);
        progressBar.setProgress(Math.max(0, Math.min(fillLevel, 100)));
        progressBar.setProgressTintList(
                ColorStateList.valueOf(getPriorityColor(fillLevel))
        );

        LinearLayout.LayoutParams progressParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(8)
                );
        progressParams.topMargin = dp(6);
        progressBar.setLayoutParams(progressParams);

        card.addView(progressBar);

        String status = container.isActive()
                ? context.getString(R.string.simulation_active)
                : context.getString(R.string.simulation_inactive);

        TextView statusText = createTextView(
                status + " • " + getLastUpdate(container.getLastSensorUpdate()),
                12,
                false,
                Color.GRAY
        );

        LinearLayout.LayoutParams statusParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
        statusParams.topMargin = dp(10);
        statusText.setLayoutParams(statusParams);
        card.addView(statusText);
        containersLayout.addView(card);
    }

    private String getPriorityName(int fillLevel) {

        if (fillLevel >= 65) {
            return context.getString(R.string.simulation_priority_urgent);
        }
        if (fillLevel >= 30) {
            return context.getString(R.string.simulation_priority_normal);
        }
        return context.getString(R.string.simulation_priority_low);
    }

    private int getPriorityColor(int fillLevel) {
        if (fillLevel >= 65) {
            return Color.parseColor("#C58D31");
        }
        if (fillLevel >= 30) {
            return Color.parseColor("#475841");
        }
        return Color.parseColor("#8A9690");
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
                return context.getString(R.string.waste_type_unknown);
        }
    }
    private String getLastUpdate(Timestamp timestamp) {
        if (timestamp == null) {
            return context.getString(R.string.simulation_last_update_unknown);
        }
        SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault());
        return context.getString(R.string.simulation_last_update, dateFormat.format(timestamp.toDate()));
    }
    private TextView createTextView(String text, int textSize, boolean bold, int color) {
        TextView textView = new TextView(context);
        textView.setText(text);
        textView.setTextSize(textSize);
        textView.setTextColor(color);
        if (bold) {
            textView.setTypeface(null, Typeface.BOLD);
        }
        return textView;
    }
    private int dp(int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density);
    }
}