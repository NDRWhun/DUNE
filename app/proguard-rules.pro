# R8 rules for the release build.

# Keep class and member names. Crash reports sent to the Jellyfin server stay readable without a mapping file,
# and class names stored outside the APK (WorkManager jobs, saved screen history) still match after an update.
-dontobfuscate

# Markwon refers to commonmark's strikethrough extension, which is not included (rule from upstream Jellyfin)
-dontwarn org.commonmark.ext.gfm.strikethrough.Strikethrough

# DUNE reads and writes a few fields by reflection. R8 cannot see those uses, so without these rules it could
# remove the fields or assume their values never change. Each rule names the code that needs it.

# BrowseGridFragment (CustomVerticalGridPresenter) reads leanback's grid adapter to add the focus zoom
-keepclassmembers class androidx.leanback.widget.VerticalGridPresenter$ViewHolder {
	androidx.leanback.widget.ItemBridgeAdapter mItemBridgeAdapter;
}

# EnhancedBrowseFragment turns staticHeight off for "Latest" rows
-keepclassmembers class org.jellyfin.androidtv.ui.itemhandling.ItemRowAdapter {
	boolean staticHeight;
}

# CustomPlaybackOverlayFragment.switchToEpisode() reads the play queue and sets the current position
-keepclassmembers class org.jellyfin.androidtv.ui.playback.PlaybackController {
	java.util.List mItems;
	int mCurrentIndex;
}

# Crash reports include BuildConfig, which ACRA reads by reflection (ReportField.BUILD_CONFIG in TelemetryService)
-keep class org.jellyfin.androidtv.BuildConfig {
	public static final <fields>;
}

# ACRA creates the report sender factory from its class (AcraPluginLoader in TelemetryService). acra-core's own
# rules keep every ACRA plugin; this keeps DUNE's factory even if those rules change.
-keep class org.jellyfin.androidtv.telemetry.TelemetryService$AcraReportSenderFactory {
	public <init>();
}
