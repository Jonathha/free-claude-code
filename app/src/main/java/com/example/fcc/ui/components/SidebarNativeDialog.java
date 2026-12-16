package com.example.fcc.ui.components;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.Consumer;
import com.example.R;

/** Native Android dialogs with the sidebar's theme. */
public final class SidebarNativeDialog {
    private SidebarNativeDialog() {}

    public static Dialog show(Context context, boolean rename, String initialTitle, int maxTitleLength,
            int panel, int strong, int text, int muted, int line, int accent,
            Runnable onDismiss, Consumer<String> onRename, Runnable onDelete) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);

        int availableWidth = dp(context, context.getResources().getConfiguration().screenWidthDp);
        int dialogWidth = Math.max(1, Math.min(dp(context, 380), availableWidth - dp(context, 32)));
        int sidePadding = Math.min(dp(context, 24), dialogWidth / 8);

        ScrollView scroll = new ScrollView(context);
        scroll.setBackground(shape(context, panel, rename ? 16 : 24, line));
        scroll.setClipToOutline(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(sidePadding, dp(context, 24), sidePadding, dp(context, rename ? 24 : 20));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        TextView heading = label(context, rename ? "Renomear" : "Excluir chat?", text, 21);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        content.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        if (!rename) {
            TextView description = label(context,
                    "O chat e seu histórico serão excluídos do aplicativo. Esta ação não pode ser desfeita.", muted, 15);
            description.setLineSpacing(dp(context, 3), 1f);
            addBelow(content, description, 10);
        }
        LimitNotice notice = new LimitNotice(context, strong, text, line);
        scroll.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { notice.cancel(); }
        });

        EditText input = null;
        if (rename) {
            input = new EditText(context);
            input.setTextColor(text);
            input.setHintTextColor(muted);
            input.setTextSize(16);
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            input.setImeOptions(EditorInfo.IME_ACTION_DONE);
            input.setHint("Nome");
            input.setContentDescription("Nome do chat");
            input.setFilters(new InputFilter[] { titleLengthFilter(maxTitleLength, () -> {
                if (dialog.isShowing()) notice.show();
            }) });
            input.setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12));
            input.setBackgroundTintList(null);
            input.setBackground(renameFieldShape(context, panel, line, false));
            input.setOnFocusChangeListener((view, focused) ->
                    view.setBackground(renameFieldShape(context, panel, focused ? accent : line, focused)));
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                GradientDrawable cursor = shape(context, accent, 1, Color.TRANSPARENT);
                cursor.setSize(dp(context, 2), dp(context, 20));
                input.setTextCursorDrawable(cursor);
            }
            input.setText(initialTitle);
            input.setSelection(input.length());
            input.setMinimumHeight(dp(context, 56));
            addBelow(content, input, 18);
        }

        LinearLayout actions = new LinearLayout(context);
        Button cancel = button(context, "Cancelar", text, strong);
        Button confirm = button(context, rename ? "Salvar" : "Excluir",
                rename ? panel : Color.WHITE, rename ? text : 0xffb91c1c);
        int buttonWidth = Math.max(0, dialogWidth - 2 * sidePadding - dp(context, 10)) / 2;
        boolean stack = context.getResources().getConfiguration().screenWidthDp < 340
                || context.getResources().getConfiguration().fontScale > 1.25f
                || buttonWidth < Math.max(requiredButtonWidth(cancel), requiredButtonWidth(confirm));
        actions.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        if (rename) {
            setButtonShape(context, cancel, text, panel, 100, line);
            setButtonShape(context, confirm, panel, text, 100, Color.TRANSPARENT);
        }
        addAction(actions, cancel, stack, false);
        addAction(actions, confirm, stack, true);
        addBelow(content, actions, 24);
        cancel.setOnClickListener(view -> dialog.dismiss());

        if (input != null) {
            EditText field = input;
            Runnable updateEnabled = () -> {
                String value = field.getText().toString().trim();
                boolean enabled = !value.isEmpty() && value.length() <= maxTitleLength && !value.equals(initialTitle);
                if (confirm.isEnabled() == enabled && confirm.getAlpha() == 1f &&
                        confirm.getCurrentTextColor() == (enabled ? panel : muted)) return;
                confirm.setEnabled(enabled);
                confirm.setAlpha(1f);
                confirm.setTextColor(enabled ? panel : muted);
                setButtonShape(context, confirm, enabled ? panel : muted,
                        enabled ? text : strong, 100, Color.TRANSPARENT);
            };
            field.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                public void onTextChanged(CharSequence s, int start, int before, int count) {}
                public void afterTextChanged(Editable value) { updateEnabled.run(); }
            });
            updateEnabled.run();
            confirm.setOnClickListener(view -> {
                String value = field.getText().toString().trim();
                if (!confirm.isEnabled() || value.isEmpty()) return;
                confirm.setEnabled(false);
                notice.cancel();
                InputMethodManager keyboard = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (keyboard != null) keyboard.hideSoftInputFromWindow(field.getWindowToken(), 0);
                onRename.accept(value);
                dialog.dismiss();
            });
            field.setOnEditorActionListener((view, action, event) -> {
                if (action != EditorInfo.IME_ACTION_DONE) return false;
                if (confirm.isEnabled()) confirm.performClick();
                return true;
            });
        } else {
            confirm.setOnClickListener(view -> {
                confirm.setEnabled(false);
                onDelete.run();
                dialog.dismiss();
            });
        }

        dialog.setContentView(scroll);
        if (input != null) {
            input.requestFocus();
        }
        dialog.setOnDismissListener(ignored -> { notice.cancel(); onDismiss.run(); });
        Window window = dialog.getWindow();
        if (window != null) {
            window.setGravity(Gravity.CENTER);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setWindowAnimations(R.style.FccSidebarDialogAnimation);
            window.setLayout(dialogWidth, WindowManager.LayoutParams.WRAP_CONTENT);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(rename ? 0.46f : 0.32f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | (rename ? WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                              : WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN));
        }
        dialog.show();
        if (window != null) {
            window.setLayout(dialogWidth, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    private static TextView label(Context context, String value, int color, int size) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(size);
        return view;
    }

    private static void addBelow(LinearLayout parent, View view, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(parent.getContext(), gap);
        parent.addView(view, params);
    }

    private static void addAction(LinearLayout parent, Button button, boolean stack, boolean second) {
        LinearLayout.LayoutParams params = stack
                ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1f);
        if (second) {
            if (stack) params.topMargin = dp(parent.getContext(), 8);
            else params.setMarginStart(dp(parent.getContext(), 10));
        }
        parent.addView(button, params);
    }

    private static int requiredButtonWidth(Button button) {
        return (int) Math.ceil(button.getPaint().measureText(button.getText().toString()))
                + button.getCompoundPaddingLeft() + button.getCompoundPaddingRight();
    }

    private static Button button(Context context, String title, int foreground, int background) {
        Button button = new Button(context);
        button.setAllCaps(false);
        button.setSingleLine(false);
        button.setMaxLines(Integer.MAX_VALUE);
        button.setText(title);
        button.setTextColor(foreground);
        button.setTextSize(15);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setMinHeight(dp(context, 48));
        button.setMinimumHeight(dp(context, 48));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        button.setStateListAnimator(null);
        button.setGravity(Gravity.CENTER);
        setButtonShape(context, button, foreground, background, 14, Color.TRANSPARENT);
        return button;
    }

    private static void setButtonShape(Context context, Button button, int foreground, int background,
            int radius, int border) {
        int ripple = (foreground & 0x00ffffff) | 0x20000000;
        button.setBackgroundTintList(null);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),
                shape(context, background, radius, border),
                shape(context, Color.WHITE, radius, Color.TRANSPARENT)));
    }

    static InputFilter titleLengthFilter(int maxLength, Runnable onLimit) {
        InputFilter.LengthFilter limit = new InputFilter.LengthFilter(maxLength);
        return (source, start, end, dest, dstart, dend) -> {
            CharSequence accepted = limit.filter(source, start, end, dest, dstart, dend);
            if (end > start && accepted != null && accepted.length() < end - start) onLimit.run();
            return accepted;
        };
    }

    private static GradientDrawable renameFieldShape(Context context, int fill, int border, boolean focused) {
        GradientDrawable drawable = shape(context, fill, 12, border);
        drawable.setStroke(dp(context, focused ? 2 : 1), border);
        return drawable;
    }

    private static final class LimitNotice {
        private final Context context;
        private final int background, foreground, border;
        private Toast toast;
        private long lastShown = -2000L;

        LimitNotice(Context context, int background, int foreground, int border) {
            this.context = context;
            this.background = background;
            this.foreground = foreground;
            this.border = border;
        }

        @SuppressWarnings("deprecation")
        void show() {
            long now = SystemClock.uptimeMillis();
            if (now - lastShown < 2000L) return;
            lastShown = now;
            cancel();
            TextView message = label(context, "O nome atingiu o tamanho máximo.", foreground, 14);
            message.setGravity(Gravity.CENTER);
            message.setMaxWidth(Math.max(1, Math.min(dp(context, 320),
                    dp(context, context.getResources().getConfiguration().screenWidthDp - 32))));
            message.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12));
            message.setBackground(shape(context, background, 14, border));
            toast = new Toast(context.getApplicationContext());
            toast.setView(message);
            toast.setDuration(Toast.LENGTH_SHORT);
            toast.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, dp(context, 48));
            toast.show();
        }

        void cancel() {
            if (toast != null) { toast.cancel(); toast = null; }
        }
    }

    private static GradientDrawable shape(Context context, int fill, int radius, int border) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radius));
        if (border != Color.TRANSPARENT) drawable.setStroke(dp(context, 1), border);
        return drawable;
    }

    private static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
