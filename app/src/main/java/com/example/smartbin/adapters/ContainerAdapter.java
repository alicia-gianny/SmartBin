package com.example.smartbin.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.smartbin.R;
import com.example.smartbin.models.Container;
import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class ContainerAdapter {

    private static final int URGENT_FILL_LEVEL = 65;
    private static final int NORMAL_FILL_LEVEL = 30;
    private final Context context;
    private final LinearLayout containerListLayout;

    public ContainerAdapter(Context context, LinearLayout containerListLayout) {
        this.context = context;
        this.containerListLayout = containerListLayout;
    }

    public void displayContainers(List<Container> containers) {
        containerListLayout.removeAllViews();
        for (Container container : containers) {
            addContainerCard(container);
        }
    }

    private void addContainerCard(Container container) {
        Number fillValue = container.getFillLevel();

        int fillLevel = fillValue != null
                ? fillValue.intValue()
                : 0;

        fillLevel = Math.max(0, Math.min(100, fillLevel));

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundResource(R.drawable.background_register_card);
        card.setElevation(dp(2));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView codeText = createTextView(
                container.getContainerCode(), 15, true, Color.parseColor("#2C3728"));

        header.addView(
                codeText,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1)
        );

        TextView priorityText = createTextView(
                getPriorityName(fillLevel), 11, true, getPriorityColor(fillLevel));

        header.addView(priorityText);
        card.addView(header);

        TextView typeText = createTextView(
                getWasteTypeName(container.getWasteType()), 13, false, Color.parseColor("#667064"));

        LinearLayout.LayoutParams typeParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        typeParams.topMargin = dp(6);
        card.addView(typeText, typeParams);

        String address = container.getAddress();

        String addressValue = address != null && !address.isEmpty()
                ? address
                : context.getString(R.string.containers_location_unavailable);

        TextView addressText = createTextView(
                context.getString(R.string.containers_address_format, addressValue),
                12, false, Color.parseColor("#667064"));

        LinearLayout.LayoutParams addressParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        addressParams.topMargin = dp(8);
        card.addView(addressText, addressParams);

        TextView fillText = createTextView(
                context.getString(R.string.containers_fill_format, fillLevel),
                16, true, Color.parseColor("#2C3728"));

        LinearLayout.LayoutParams fillParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        fillParams.topMargin = dp(12);
        card.addView(fillText, fillParams);
        ProgressBar fillProgress = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        fillProgress.setMax(100);
        fillProgress.setProgress(fillLevel);
        fillProgress.setProgressTintList(ColorStateList.valueOf(getPriorityColor(fillLevel)));
        fillProgress.setProgressBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#E6EBEE")));
        LinearLayout.LayoutParams progressParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(9));

        progressParams.topMargin = dp(7);
        card.addView(fillProgress, progressParams);
        String coordinates;
        Double latitude = container.getLatitude();
        Double longitude = container.getLongitude();

        if (latitude != null && longitude != null) {
            coordinates = context.getString(R.string.containers_coordinates_format, latitude, longitude);
        } else {
            coordinates = context.getString(R.string.containers_location_unavailable);
        }

        TextView coordinatesText = createTextView(coordinates, 11, false, Color.parseColor("#667064"));
        LinearLayout.LayoutParams coordinatesParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        coordinatesParams.topMargin = dp(9);
        card.addView(coordinatesText, coordinatesParams);

        TextView updateText = createTextView(
                getLastSensorUpdate(container.getLastSensorUpdate()), 11, false,
                Color.parseColor("#667064")
        );

        LinearLayout.LayoutParams updateParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        updateParams.topMargin = dp(6);
        card.addView(updateText, updateParams);
        containerListLayout.addView(card);
    }
    private String getPriorityName(int fillLevel) {
        if (fillLevel >= URGENT_FILL_LEVEL) {
            return context.getString(R.string.containers_priority_urgent);
        }
        if (fillLevel >= NORMAL_FILL_LEVEL) {
            return context.getString(R.string.containers_priority_normal);
        }
        return context.getString(R.string.containers_priority_low);
    }

    private int getPriorityColor(int fillLevel) {
        if (fillLevel >= URGENT_FILL_LEVEL) {
            return Color.parseColor("#C58D31");
        }
        if (fillLevel >= NORMAL_FILL_LEVEL) {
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
                return wasteType;
        }
    }

    private String getLastSensorUpdate(Timestamp timestamp) {
        if (timestamp == null) {
            return context.getString(
                    R.string.containers_last_update_unknown
            );
        }
        SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault());
        return context.getString(R.string.containers_last_update_format, formatter.format(timestamp.toDate()));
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
        return (int) (value * context.getResources()
                .getDisplayMetrics().density);
    }
}