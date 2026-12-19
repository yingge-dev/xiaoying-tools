package cn.xiaoying.tools;

import android.content.*;
import android.util.Log;

/** Restores a saved refresh-rate selection after a normal boot or a framework soft restart. */
public final class BootReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context context, Intent intent) {
    if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
    SharedPreferences p = context.getSharedPreferences("xPrefs", 0);
    int low = p.getInt(RateService.ACTIVE_LOW, 0), high = p.getInt(RateService.ACTIVE_HIGH, 0);
    if (low <= 0 || high < low) return;
    try {
      Log.i("XiaoyingRate", "boot completed; restoring saved selection " + low + "-" + high);
      context.startForegroundService(
          new Intent(context, RateService.class).setAction(RateService.RESUME));
    } catch (Exception e) {
      Log.e("XiaoyingRate", "boot restore failed", e);
    }
  }
}
