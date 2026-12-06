package com.google.firebase.crashlytics
class FirebaseCrashlytics {
    fun recordException(e: Exception) {}
    companion object { fun getInstance() = FirebaseCrashlytics() }
}
