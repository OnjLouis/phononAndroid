package me.onj.phonon.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ManageLanguagesDialog {
    private final Activity activity;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<LanguagePacks.Pack, CheckBox> rows = new LinkedHashMap<>();
    private final Map<LanguagePacks.Pack, Boolean> available = new HashMap<>();
    private final Map<LanguagePacks.Pack, Boolean> removable = new HashMap<>();
    private final Runnable changed;
    private final Path root;
    private long knownRevision = -1;
    private final Runnable refresh = this::refresh;
    private Button selectAll, download, remove, cancel;
    private TextView completion;
    private boolean changingSelection;
    private AlertDialog dialog;

    ManageLanguagesDialog(Activity activity, Runnable changed) {
        this.activity = activity;
        this.changed = changed;
        root = LanguagePackJobs.root(activity);
    }

    void show() {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout contents = new LinearLayout(activity);
        int padding = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        contents.setOrientation(LinearLayout.VERTICAL);
        contents.setPadding(padding, 0, padding, 0);
        selectAll = new Button(activity);
        selectAll.setText(activity.getString(R.string.select_all));
        selectAll.setOnClickListener(view -> toggleAll());
        contents.addView(selectAll);
        completion = new TextView(activity);
        completion.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        completion.setVisibility(View.GONE);
        contents.addView(completion);
        List<LanguagePacks.Pack> order = new ArrayList<>(LanguagePacks.CATALOGUE);
        for (LanguagePacks.Pack item : order) available.put(item, LanguagePacks.installed(root, item) != null);
        order.sort(Comparator.comparing((LanguagePacks.Pack item) -> !available.get(item))
                .thenComparing(this::name, java.text.Collator.getInstance(activity.getResources().getConfiguration().getLocales().get(0))));
        for (LanguagePacks.Pack item : order) {
            CheckBox check = new CheckBox(activity);
            check.setOnCheckedChangeListener((view, checked) -> {
                if (!changingSelection) updateButtons(LanguagePackJobs.snapshot().busy());
            });
            contents.addView(check);
            rows.put(item, check);
        }
        cancel = new Button(activity);
        cancel.setText(activity.getString(R.string.cancel_download));
        cancel.setOnClickListener(view -> LanguagePackJobs.cancel());
        contents.addView(cancel);
        scroll.addView(contents);
        dialog = new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.manage_languages)).setView(scroll)
                .setPositiveButton(activity.getString(R.string.download_selected), null).setNeutralButton(activity.getString(R.string.remove_selected), null)
                .setNegativeButton(activity.getString(R.string.close), null).create();
        dialog.setOnDismissListener(ignored -> { main.removeCallbacks(refresh); changed.run(); });
        dialog.show();
        download = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        remove = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        download.setOnClickListener(view -> start(false));
        remove.setOnClickListener(view -> confirmRemoval());
        refresh();
    }

    private String name(LanguagePacks.Pack item) { return item.locale().getDisplayLanguage(activity.getResources().getConfiguration().getLocales().get(0)); }

    private boolean allSelected() { return rows.values().stream().allMatch(CheckBox::isChecked); }

    private void toggleAll() {
        boolean select = !allSelected();
        changingSelection = true;
        try {
            for (CheckBox check : rows.values()) check.setChecked(select);
        } finally {
            changingSelection = false;
        }
        updateButtons(LanguagePackJobs.snapshot().busy());
    }

    private List<LanguagePacks.Pack> selected(boolean removal) {
        List<LanguagePacks.Pack> items = new ArrayList<>();
        for (var row : rows.entrySet()) {
            boolean hasFiles = Boolean.TRUE.equals(removable.get(row.getKey()));
            if (row.getValue().isChecked() && hasFiles == removal) items.add(row.getKey());
        }
        return items;
    }

    private void start(boolean removal) {
        if (LanguagePackJobs.start(activity, selected(removal), removal)) {
            changed.run();
            refresh();
        }
    }

    private void confirmRemoval() {
        List<String> names = new ArrayList<>();
        for (LanguagePacks.Pack item : selected(true)) names.add(name(item));
        if (names.isEmpty()) return;
        new AlertDialog.Builder(activity).setTitle(activity.getString(R.string.remove_selected_languages))
                .setMessage(String.join(", ", names)).setPositiveButton(activity.getString(R.string.remove), (d, which) -> start(true))
                .setNegativeButton(activity.getString(R.string.cancel), null).show();
    }

    private void updateButtons(boolean busy) {
        if (download == null || remove == null) return;
        String selectionLabel = allSelected() ? activity.getString(R.string.clear_selection) : activity.getString(R.string.select_all);
        if (!selectionLabel.contentEquals(selectAll.getText())) selectAll.setText(selectionLabel);
        download.setEnabled(!busy && !selected(false).isEmpty());
        remove.setEnabled(!busy && !selected(true).isEmpty());
        cancel.setEnabled(busy);
    }

    private void refresh() {
        main.removeCallbacks(refresh);
        if (!dialog.isShowing() || activity.isDestroyed()) return;
        var current = LanguagePackJobs.snapshot();
        if (knownRevision != current.revision()) {
            knownRevision = current.revision();
            String announcement = current.announcement(activity);
            completion.setVisibility(announcement.isEmpty() ? View.GONE : View.VISIBLE);
            if (!announcement.contentEquals(completion.getText())) completion.setText(announcement);
            for (LanguagePacks.Pack item : rows.keySet()) {
                available.put(item, LanguagePacks.installed(root, item) != null);
                removable.put(item, LanguagePacks.hasFiles(root, item));
            }
        }
        for (var row : rows.entrySet()) {
            LanguagePacks.Pack item = row.getKey();
            boolean installed = Boolean.TRUE.equals(available.get(item));
            var job = current.items().get(item.code());
            String state = installed ? activity.getString(R.string.installed) : Boolean.TRUE.equals(removable.get(item)) ? activity.getString(R.string.incomplete_remove_to_retry) : activity.getString(R.string.available);
            if (job != null) {
                state = switch (job.stage()) {
                    case QUEUED -> activity.getString(R.string.queued);
                    case DOWNLOADING -> activity.getString(R.string.download_progress, java.text.NumberFormat.getPercentInstance(activity.getResources().getConfiguration().getLocales().get(0)).format(job.percent() / 100.0));
                    case REMOVING -> activity.getString(R.string.removing);
                    case CANCELLED -> activity.getString(R.string.cancelled);
                    case FAILED -> activity.getString(job.detail() == 0 ? R.string.failed_try_again : job.detail());
                    case COMPLETE -> state;
                };
            }
            String label = name(item) + ", " + Math.round(item.size() / 1_000_000.0) + " MB, " + state;
            CheckBox view = row.getValue();
            if (!label.contentEquals(view.getText())) view.setText(label);
        }
        String cancelLabel = current.busy() && current.removing() ? activity.getString(R.string.cancel_removal) : activity.getString(R.string.cancel_download);
        if (!cancelLabel.contentEquals(cancel.getText())) cancel.setText(cancelLabel);
        updateButtons(current.busy());
        if (current.busy()) main.postDelayed(refresh, 350);
    }
}
