package org.runnerup.view

import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.TIRAMISU])
class DetailScreenScreenshotTest {

    @Test
    fun testDetailActivityBaseline() {
        ActivityScenario.launch(DetailActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                // Render legacy detail view baseline
            }
        }
    }
}
