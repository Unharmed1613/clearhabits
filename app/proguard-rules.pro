# State saved by one version of the app is restored by the next. It finds these classes of the
# libraries by name, which R8 would otherwise give anew in every build.
-keepnames class androidx.compose.runtime.ParcelableSnapshotMutable*State
-keepnames class androidx.compose.ui.platform.ParcelableMapHolder
-keepnames class androidx.activity.result.ActivityResult
