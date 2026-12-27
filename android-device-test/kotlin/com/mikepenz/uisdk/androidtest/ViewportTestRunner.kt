package com.mikepenz.uisdk.androidtest

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.Gravity
import androidx.test.runner.AndroidJUnitRunner

/**
 * Gives every test activity the viewport of the desktop tests, whatever the display of the device: a 1024x768 px window in the
 * top left corner at one pixel per dp. Not every device
 * can change its display, so `wm size` alone does not do.
 */
class ViewportTestRunner : AndroidJUnitRunner() {
    override fun newActivity(cl: ClassLoader?, className: String?, intent: Intent?): Activity =
        super.newActivity(cl, className, intent).also { activity ->
            // Has to happen before the activity reads its resources, so before it is attached.
            (activity as? ContextThemeWrapper)?.applyOverrideConfiguration(
                Configuration().apply {
                    densityDpi = DENSITY_DPI
                    screenWidthDp = WIDTH
                    screenHeightDp = HEIGHT
                    smallestScreenWidthDp = HEIGHT
                    orientation = Configuration.ORIENTATION_LANDSCAPE
                },
            )
        }

    // The test's own `density` is read from the application context.
    @Suppress("DEPRECATION")
    override fun callApplicationOnCreate(app: Application) {
        val resources = targetContext.resources
        val configuration = Configuration(resources.configuration).apply { densityDpi = DENSITY_DPI }
        resources.updateConfiguration(configuration, resources.displayMetrics)
        super.callApplicationOnCreate(app)
    }

    override fun callActivityOnCreate(activity: Activity, icicle: Bundle?) {
        super.callActivityOnCreate(activity, icicle)
        activity.window.setGravity(Gravity.TOP or Gravity.LEFT)
        activity.window.setLayout(WIDTH, HEIGHT)
    }

    private companion object {
        const val DENSITY_DPI = 160
        const val WIDTH = 1024
        const val HEIGHT = 768
    }
}
