package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.preferences.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ar")
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("مراقب سرعه الانترنت", appName)
  }

  @Test
  fun `locale helper switches between arabic and english strings`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    LocaleHelper.saveLanguageSync(context, AppLanguage.ENGLISH)
    val enContext = LocaleHelper.wrapContext(context)
    assertEquals("Internet Speed Monitor", enContext.getString(R.string.app_name))
    assertEquals("Abbas Al-Dhari", enContext.getString(R.string.developer_name))
    assertEquals("https://speed.is-great.net/", enContext.getString(R.string.developer_website))

    LocaleHelper.saveLanguageSync(context, AppLanguage.ARABIC)
    val arContext = LocaleHelper.wrapContext(context)
    assertEquals("مراقب سرعه الانترنت", arContext.getString(R.string.app_name))
    assertEquals("عباس الذاري", arContext.getString(R.string.developer_name))
    assertEquals("https://speed.is-great.net/", arContext.getString(R.string.developer_website))
  }
}
