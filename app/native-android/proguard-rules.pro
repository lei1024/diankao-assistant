# One-time migration of legacy local data (no web UI, no arbitrary web navigation).
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
