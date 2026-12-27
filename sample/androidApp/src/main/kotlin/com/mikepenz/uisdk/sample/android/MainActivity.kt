package com.mikepenz.uisdk.sample.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.mikepenz.uisdk.sample.showSample

/** The sample app. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // `WithAgent` has one definition per build type: `src/debug` and `src/release`.
        showSample { WithAgent(it) }
    }
}
