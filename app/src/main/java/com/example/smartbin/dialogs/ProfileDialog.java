package com.example.smartbin.dialogs;

import android.app.Activity;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.smartbin.R;
import com.example.smartbin.services.ProfileService;

public class ProfileDialog {

    private final Activity activity;
    private final ProfileService profileService;

    public ProfileDialog(Activity activity, ProfileService profileService) {
        this.activity = activity;
        this.profileService = profileService;
    }

    public void showChangePasswordDialog() {
        LinearLayout form = new LinearLayout(activity);

        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));

        EditText currentPasswordInput = createPasswordInput(R.string.profile_current_password);
        EditText newPasswordInput = createPasswordInput(R.string.profile_new_password);
        EditText confirmPasswordInput = createPasswordInput(R.string.profile_confirm_password);

        form.addView(currentPasswordInput);
        addDialogField(form, newPasswordInput);
        addDialogField(form, confirmPasswordInput);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.profile_password_title)
                .setView(form)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.profile_password_save, null)
                .create();

        dialog.setOnShowListener(unused -> {

            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);

            positiveButton.setOnClickListener(v -> {

                String currentPassword = currentPasswordInput.getText().toString();
                String newPassword = newPasswordInput.getText().toString();
                String confirmPassword = confirmPasswordInput.getText().toString();
                ProfileService.PasswordValidationResult result =
                        profileService.validatePassword(currentPassword, newPassword, confirmPassword);

                if (result != ProfileService.PasswordValidationResult.VALID) {
                    showPasswordValidationError(result, currentPasswordInput, newPasswordInput, confirmPasswordInput);
                    return;
                }
                updatePassword(currentPassword, newPassword, confirmPassword, dialog);
            });
        });

        dialog.show();
    }

    private void showPasswordValidationError(
            ProfileService.PasswordValidationResult result,
            EditText currentPasswordInput,
            EditText newPasswordInput,
            EditText confirmPasswordInput
    ) {

        switch (result) {
            case CURRENT_PASSWORD_REQUIRED:
                currentPasswordInput.setError(activity.getString(R.string.profile_current_password_required));
                break;
            case PASSWORD_TOO_SHORT:
                newPasswordInput.setError(activity.getString(R.string.profile_password_short));
                break;
            case PASSWORD_SAME:
                newPasswordInput.setError(activity.getString(R.string.profile_password_same));
                break;
            case PASSWORD_MISMATCH:
                confirmPasswordInput.setError(activity.getString(R.string.profile_password_mismatch));
                break;
            case VALID:
                break;
        }
    }
    private void updatePassword(String currentPassword, String newPassword, String confirmPassword, AlertDialog dialog) {

        setDialogLoading(dialog, true);
        profileService.changePassword(currentPassword, newPassword, confirmPassword, error -> {
                if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                    return;
                }
                setDialogLoading(dialog, false);

                if (error == null) {
                    Toast.makeText(activity, R.string.profile_password_success, Toast.LENGTH_LONG).show();
                    dialog.dismiss();
                } else {
                    String message = error.getMessage() != null
                            ? error.getMessage()
                            : activity.getString(
                            R.string.profile_password_error
                    );
                    Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
                }
            }
        );
    }

    private void setDialogLoading(AlertDialog dialog, boolean loading) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!loading);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(!loading);
        dialog.setCancelable(!loading);
        dialog.setCanceledOnTouchOutside(!loading);
    }

    public void showLogoutConfirmation(Runnable onConfirm) {

        new AlertDialog.Builder(activity)
                .setTitle(R.string.profile_logout_title)
                .setMessage(R.string.profile_logout_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.profile_logout, (dialog, which) -> onConfirm.run()).show();
    }

    private EditText createPasswordInput(int hintResource) {
        EditText input = new EditText(activity);
        input.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        input.setBackgroundResource(R.drawable.background_edittext);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setHint(hintResource);

        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setSingleLine(true);

        return input;
    }

    private void addDialogField(LinearLayout parent, EditText field) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) field.getLayoutParams();
        params.topMargin = dp(10);
        field.setLayoutParams(params);
        parent.addView(field);
    }
    private int dp(int value) {
        return (int) (value * activity.getResources().getDisplayMetrics().density);
    }
}