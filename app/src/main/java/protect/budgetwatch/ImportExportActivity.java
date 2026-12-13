package protect.budgetwatch;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.util.Pair;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.Date;

/**
 * Streamlined Backup & Restore screen supporting CSV and JSON via Android Storage Access Framework.
 */
public class ImportExportActivity extends AppCompatActivity
{
    private static final String TAG = "BudgetWatch";
    private static final String EXPORT_BASE_NAME = "BudgetWatch";

    private MaterialButtonToggleGroup exportFormatToggle;
    private TextView exportDateRangeText;
    private MaterialButton clearDateRangeButton;

    private ImportExportTask activeTask;
    private Long exportStartDateMs = null;
    private Long exportEndDateMs = null;
    private DataFormat pendingExportFormat = DataFormat.CSV;

    private final ActivityResultLauncher<Intent> createExportDocLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result ->
            {
                if (result.getResultCode() != RESULT_OK || result.getData() == null)
                {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null)
                {
                    return;
                }
                exportToUri(uri, pendingExportFormat);
            });

    private final ActivityResultLauncher<Intent> openImportDocLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result ->
            {
                if (result.getResultCode() != RESULT_OK || result.getData() == null)
                {
                    return;
                }
                Uri uri = result.getData().getData();
                if (uri == null)
                {
                    return;
                }
                importFromUri(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.import_export_activity);
        AppPreferences.applySystemBarAppearance(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        exportFormatToggle = findViewById(R.id.exportFormatToggle);
        exportDateRangeText = findViewById(R.id.exportDateRangeText);
        clearDateRangeButton = findViewById(R.id.btnClearExportDateRange);

        findViewById(R.id.btnExportDateRange).setOnClickListener(v -> showDateRangePicker());
        clearDateRangeButton.setOnClickListener(v ->
        {
            exportStartDateMs = null;
            exportEndDateMs = null;
            exportDateRangeText.setText(R.string.allDates);
            clearDateRangeButton.setVisibility(View.GONE);
        });

        findViewById(R.id.btnExportSave).setOnClickListener(v -> launchSaveExportPicker());
        findViewById(R.id.btnExportShare).setOnClickListener(v -> exportAndShare());
        findViewById(R.id.btnImportChooseFile).setOnClickListener(v -> launchImportPicker());
    }

    private DataFormat getSelectedExportFormat()
    {
        return exportFormatToggle.getCheckedButtonId() == R.id.btnFormatJson
                ? DataFormat.JSON
                : DataFormat.CSV;
    }

    private void showDateRangePicker()
    {
        MaterialDatePicker.Builder<Pair<Long, Long>> builder = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.selectDateRangeTitle);
        if (exportStartDateMs != null && exportEndDateMs != null)
        {
            builder.setSelection(new Pair<>(
                    CalendarUtil.localMsToUtcPickerMs(exportStartDateMs),
                    CalendarUtil.localMsToUtcPickerMs(exportEndDateMs)
            ));
        }

        MaterialDatePicker<Pair<Long, Long>> picker = builder.build();
        picker.addOnPositiveButtonClickListener(selection ->
        {
            if (selection != null && selection.first != null && selection.second != null)
            {
                exportStartDateMs = CalendarUtil.utcPickerMsToLocalStartOfDay(selection.first);
                exportEndDateMs = CalendarUtil.utcPickerMsToLocalEndOfDay(selection.second);

                DateFormat df = DateFormat.getDateInstance(DateFormat.MEDIUM);
                String range = df.format(new Date(exportStartDateMs))
                        + " – "
                        + df.format(new Date(exportEndDateMs));
                exportDateRangeText.setText(range);
                clearDateRangeButton.setVisibility(View.VISIBLE);
            }
        });
        picker.show(getSupportFragmentManager(), "export_date_range");
    }

    private void launchSaveExportPicker()
    {
        pendingExportFormat = getSelectedExportFormat();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(pendingExportFormat.mimetype());
        intent.putExtra(Intent.EXTRA_TITLE, EXPORT_BASE_NAME + "." + pendingExportFormat.extension());
        createExportDocLauncher.launch(intent);
    }

    private void exportToUri(Uri uri, DataFormat format)
    {
        try
        {
            OutputStream outputStream = getContentResolver().openOutputStream(uri);
            if (outputStream == null)
            {
                showResultDialog(false, true, null);
                return;
            }
            activeTask = new ImportExportTask(
                    this,
                    format,
                    outputStream,
                    success -> showResultDialog(success, true, null),
                    exportStartDateMs,
                    exportEndDateMs
            );
            activeTask.execute();
        }
        catch (FileNotFoundException e)
        {
            Log.e(TAG, "Failed to open export destination URI", e);
            showResultDialog(false, true, null);
        }
    }

    private void exportAndShare()
    {
        DataFormat format = getSelectedExportFormat();
        File exportDir = getExternalFilesDir(null);
        if (exportDir == null)
        {
            exportDir = getCacheDir();
        }
        final File exportFile = new File(exportDir, EXPORT_BASE_NAME + "." + format.extension());

        activeTask = new ImportExportTask(
                this,
                format,
                exportFile,
                success ->
                {
                    if (success)
                    {
                        Uri outputUri = FileProvider.getUriForFile(
                                ImportExportActivity.this,
                                BuildConfig.APPLICATION_ID,
                                exportFile
                        );
                        Intent sendIntent = new Intent(Intent.ACTION_SEND);
                        sendIntent.putExtra(Intent.EXTRA_STREAM, outputUri);
                        sendIntent.setType(format.mimetype());
                        sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(sendIntent, getString(R.string.sendLabel)));
                    }
                    else
                    {
                        showResultDialog(false, true, null);
                    }
                },
                exportStartDateMs,
                exportEndDateMs
        );
        activeTask.execute();
    }

    private void launchImportPicker()
    {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/csv",
                "text/comma-separated-values",
                "application/csv",
                "text/plain",
                "application/json",
                "application/octet-stream"
        });
        openImportDocLauncher.launch(intent);
    }

    private void importFromUri(Uri uri)
    {
        String displayName = resolveDisplayName(uri);
        DataFormat format = detectFormat(uri, displayName);
        if (format == null)
        {
            showResultDialog(false, false, displayName);
            return;
        }

        try
        {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            if (inputStream == null)
            {
                showResultDialog(false, false, displayName);
                return;
            }
            activeTask = new ImportExportTask(
                    this,
                    format,
                    inputStream,
                    success -> showResultDialog(success, false, displayName)
            );
            activeTask.execute();
        }
        catch (FileNotFoundException e)
        {
            Log.e(TAG, "Failed to open import file", e);
            showResultDialog(false, false, displayName);
        }
    }

    DataFormat detectFormat(Uri uri, String displayName)
    {
        if (displayName != null)
        {
            String lower = displayName.toLowerCase();
            if (lower.endsWith(".json"))
            {
                return DataFormat.JSON;
            }
            if (lower.endsWith(".csv"))
            {
                return DataFormat.CSV;
            }
        }

        String ext = MimeTypeMap.getFileExtensionFromUrl(uri.toString());
        if ("json".equalsIgnoreCase(ext))
        {
            return DataFormat.JSON;
        }
        if ("csv".equalsIgnoreCase(ext))
        {
            return DataFormat.CSV;
        }

        if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))
        {
            String mimeType = getContentResolver().getType(uri);
            if (mimeType != null)
            {
                String lowerMime = mimeType.toLowerCase();
                if (lowerMime.contains("json"))
                {
                    return DataFormat.JSON;
                }
                if (lowerMime.contains("csv") || lowerMime.equals("text/comma-separated-values"))
                {
                    return DataFormat.CSV;
                }
            }
        }
        return null;
    }

    private String resolveDisplayName(Uri uri)
    {
        if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))
        {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null))
            {
                if (cursor != null && cursor.moveToFirst())
                {
                    int nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIdx >= 0)
                    {
                        String name = cursor.getString(nameIdx);
                        if (name != null && !name.isEmpty())
                        {
                            return name;
                        }
                    }
                }
            }
            catch (Exception e)
            {
                Log.w(TAG, "Unable to query display name for URI", e);
            }
        }
        String lastSegment = uri.getLastPathSegment();
        return lastSegment != null ? lastSegment : uri.toString();
    }

    private void showResultDialog(boolean success, boolean isExport, String filename)
    {
        int titleId;
        String message;
        if (isExport)
        {
            titleId = success ? R.string.exportSuccessfulTitle : R.string.exportFailedTitle;
            message = getString(success ? R.string.exportCompleteMessage : R.string.exportFailedMessage);
        }
        else
        {
            titleId = success ? R.string.importSuccessfulTitle : R.string.importFailedTitle;
            String label = filename != null ? filename : "";
            message = getString(success ? R.string.importedFrom : R.string.importFailed, label);
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(titleId)
                .setMessage(message)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    @Override
    protected void onDestroy()
    {
        if (activeTask != null && activeTask.getStatus() == AsyncTask.Status.RUNNING)
        {
            activeTask.cancel(true);
        }
        super.onDestroy();
    }
}
