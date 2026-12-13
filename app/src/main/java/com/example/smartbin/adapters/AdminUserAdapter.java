package com.example.smartbin.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.smartbin.R;
import com.example.smartbin.models.User;

import java.util.List;

public class AdminUserAdapter {

    private final Context context;
    private final LinearLayout driversLayout;
    private final OnDriverClickListener listener;

    public interface OnDriverClickListener {
        void onDriverClick(User driver);
    }

    public AdminUserAdapter(Context context, LinearLayout driversLayout, OnDriverClickListener listener) {
        this.context = context;
        this.driversLayout = driversLayout;
        this.listener = listener;
    }

    public void displayDrivers(List<User> drivers) {
        driversLayout.removeAllViews();
        for (User driver : drivers) {
            addDriverCard(driver);
        }
    }

    private void addDriverCard(User driver) {

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setElevation(dp(2));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);
        GradientDrawable background = createBackground("#FFFFFF", 12);
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#22475841")), background, null));

        TextView avatar = createTextView(getInitials(driver), 18, "#475841", true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(createBackground("#E6EBEE", 24));

        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        avatarParams.setMarginEnd(dp(12));
        card.addView(avatar, avatarParams);
        LinearLayout informationLayout = new LinearLayout(context);

        informationLayout.setOrientation(LinearLayout.VERTICAL);
        informationLayout.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView nameText = createTextView(getValue(driver.getFullName()), 16, "#2C3728", true);
        TextView emailText = createTextView(getValue(driver.getEmail()), 12, "#667064", false);

        TextView statusText = createTextView(
                context.getString(driver.isActive()
                                ? R.string.admin_status_active
                                : R.string.admin_status_inactive
                ),
                12, driver.isActive() ? "#475841" : "#A94442", true
        );

        emailText.setPadding(0, dp(4), 0, 0);
        statusText.setPadding(0, dp(6), 0, 0);

        informationLayout.addView(nameText);
        informationLayout.addView(emailText);
        informationLayout.addView(statusText);

        card.addView(informationLayout);

        TextView arrowText = createTextView("\u203A", 28, "#475841", false);
        arrowText.setPadding(dp(12), 0, 0, 0);
        card.addView(arrowText);
        card.setClickable(true);
        card.setFocusable(true);

        card.setOnClickListener(v -> {listener.onDriverClick(driver);});
        driversLayout.addView(card);
    }

    private TextView createTextView(String text, int textSize, String color, boolean bold) {

        TextView textView = new TextView(context);
        textView.setText(text);
        textView.setTextSize(textSize);
        textView.setTextColor(Color.parseColor(color));

        if (bold) {
            textView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return textView;
    }

    private GradientDrawable createBackground(String color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.parseColor(color));
        background.setCornerRadius(dp(radius));
        return background;
    }

    private String getInitials(User driver) {

        String initials = "";
        String firstName = driver.getFirstName();
        String lastName = driver.getLastName();

        if (firstName != null && !firstName.trim().isEmpty()) {
            initials += firstName.trim().substring(0, 1);
        }

        if (lastName != null && !lastName.trim().isEmpty()) {
            initials += lastName.trim().substring(0, 1);
        }

        return initials.isEmpty()
                ? "?"
                : initials.toUpperCase(
                java.util.Locale.ROOT
        );
    }
    private String getValue(String value) {
        return value == null || value.trim().isEmpty()
                ? context.getString(R.string.admin_value_unavailable) : value;
    }
    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}