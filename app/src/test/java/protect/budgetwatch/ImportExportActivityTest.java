package protect.budgetwatch;

import android.net.Uri;
import android.view.View;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class ImportExportActivityTest
{
    private ImportExportActivity activity;

    @Before
    public void setUp()
    {
        ShadowLog.stream = System.out;
        activity = Robolectric.setupActivity(ImportExportActivity.class);
    }

    @Test
    public void initialUiShowsExportAndImportCards()
    {
        assertNotNull(activity.findViewById(R.id.btnExportSave));
        assertNotNull(activity.findViewById(R.id.btnExportShare));
        assertNotNull(activity.findViewById(R.id.btnImportChooseFile));

        TextView dateRange = activity.findViewById(R.id.exportDateRangeText);
        assertEquals(activity.getString(R.string.allDates), dateRange.getText().toString());
        assertEquals(View.GONE, activity.findViewById(R.id.btnClearExportDateRange).getVisibility());
    }

    @Test
    public void detectsCsvAndJsonFormatsFromDisplayNameOrUri()
    {
        Uri genericUri = Uri.parse("content://com.android.providers.downloads/document/42");
        assertEquals(DataFormat.CSV, activity.detectFormat(genericUri, "BudgetWatch.csv"));
        assertEquals(DataFormat.JSON, activity.detectFormat(genericUri, "backup_2026.JSON"));
        assertEquals(DataFormat.CSV, activity.detectFormat(Uri.parse("file:///tmp/data.csv"), null));
        assertEquals(DataFormat.JSON, activity.detectFormat(Uri.parse("file:///tmp/data.json"), null));
        assertNull(activity.detectFormat(genericUri, "notes.txt"));
    }
}
