package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * Safely unwraps any [ContextWrapper] chain (such as Compose or Hilt/Lifecycle wrappers)
 * to locate the hosting [Activity] required by Credential Manager, Google Play Billing, and AdMob.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
