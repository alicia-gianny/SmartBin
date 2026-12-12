package com.example.smartbin.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.smartbin.R;
import com.example.smartbin.models.RouteStop;
import com.google.firebase.firestore.DocumentSnapshot;

public class RouteAdapter {
    private final Context context;
    public RouteAdapter(Context context) {
        this.context = context;
    }

    public LinearLayout createStopCard(RouteStop stop) {
        String containerCode = stop.getEffectiveContainerCode();
        if (containerCode == null || containerCode.isEmpty()) {
            containerCode = context.getString(R.string.route_unknown_container);
        }
        String address = stop.getEffectiveAddress();
        Number fillLevel = stop.getEffectiveFillLevel();
        String status = stop.getStatus();
        String priority = stop.getPriority();
        LinearLayout card = createCard();
        TextView title = createTextView(context.getString(
                        R.string.route_stop_title,
                        stop.getSequence(),
                        containerCode
                ), 15, true, Color.parseColor("#2C3728"));
        card.addView(title);

        if (address != null && !address.isEmpty()) {
            TextView addressText = createTextView(address, 13, false, Color.parseColor("#667064"));
            LinearLayout.LayoutParams addressParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            addressParams.topMargin = dp(5);
            addressText.setLayoutParams(addressParams);
            card.addView(addressText);
        }

        String fillText = fillLevel != null
                ? context.getString(
                R.string.route_fill_level_format,
                fillLevel.intValue()
        )
                : context.getString(R.string.route_fill_level_unknown);

        String statusText = status != null
                ? status
                : context.getString(R.string.route_status_unknown);

        String priorityText = priority != null
                ? priority
                : context.getString(R.string.route_priority_normal);

        TextView details = createTextView(
                fillText + "  |  " + priorityText + "  |  " + statusText,
                12,
                false,
                Color.parseColor("#667064")
        );

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        detailsParams.topMargin = dp(8);
        details.setLayoutParams(detailsParams);

        card.addView(details);

        return card;
    }

    public LinearLayout createCandidateCard(DocumentSnapshot document, int fillLevel, int urgentThreshold) {
        String containerCode = document.getString("containerCode");

        if (containerCode == null) {
            containerCode = document.getId();
        }

        String address = document.getString("address");
        boolean urgent = fillLevel >= urgentThreshold;

        LinearLayout card = createCard();

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView codeText = createTextView(
                containerCode,
                15,
                true,
                Color.parseColor("#2C3728")
        );

        LinearLayout.LayoutParams codeParams =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        codeText.setLayoutParams(codeParams);
        TextView priorityText = createTextView(
                urgent ? context.getString(R.string.route_priority_urgent) : context.getString(R.string.route_priority_normal), 11, true,
                Color.parseColor(urgent ? "#C58D31" : "#475841")
        );

        header.addView(codeText);
        header.addView(priorityText);
        card.addView(header);

        if (address != null && !address.isEmpty()) {

            TextView addressText = createTextView(
                    address, 13, false, Color.parseColor("#667064"));

            LinearLayout.LayoutParams addressParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            addressParams.topMargin = dp(6);
            addressText.setLayoutParams(addressParams);
            card.addView(addressText);
        }

        TextView fillText = createTextView(
                context.getString(R.string.route_fill_level_format, fillLevel),
                12, true, Color.parseColor("#475841"));

        LinearLayout.LayoutParams fillParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        fillParams.topMargin = dp(8);
        fillText.setLayoutParams(fillParams);
        card.addView(fillText);
        return card;
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackgroundResource(R.drawable.background_register_card);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(10);
        card.setLayoutParams(cardParams);

        return card;
    }

    private TextView createTextView(String text, float textSize, boolean bold, int textColor) {
        TextView textView = new TextView(context);
        textView.setText(text);
        textView.setTextSize(textSize);
        textView.setTextColor(textColor);
        textView.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return textView;
    }

    private int dp(float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
