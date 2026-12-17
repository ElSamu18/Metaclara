package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("MetaClara", appName)
  }

  @Test
  fun `share qr drawable and official url are valid`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val drawable = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.qr_metaclara_share)
    org.junit.Assert.assertNotNull(drawable)
    org.junit.Assert.assertEquals("https://metaclara-ahorro-inteligente.ai.studio/", com.example.ui.modals.METACLARA_SHARE_URL)
    org.junit.Assert.assertTrue(com.example.ui.modals.METACLARA_SHARE_TEXT.contains("metaclara-ahorro-inteligente.ai.studio"))
  }
}
