# App-specific R8 rules. Libraries ship their own consumer rules.

# ACRA reads build fields from BuildConfig by reflection (OgohApplication.initAcra).
-keep class uz.itcode.ogoh.BuildConfig { *; }
