package protect.budgetwatch;

import android.app.Application;

public class BudgetWatchApplication extends Application
{
    @Override
    public void onCreate()
    {
        super.onCreate();
        AppPreferences.applyTheme(this);
    }
}
