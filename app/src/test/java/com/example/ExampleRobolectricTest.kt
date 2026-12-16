package com.example

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Velo", appName)
  }

  private fun dumpTree(v: View, indent: String = ""): String {
    val sb = StringBuilder("$indent${v.javaClass.simpleName}(${v.width}x${v.height},vis=${v.visibility},att=${v.isAttachedToWindow})\n")
    if (v is ViewGroup) {
      for (i in 0 until v.childCount) {
        sb.append(dumpTree(v.getChildAt(i), "$indent  "))
      }
    }
    return sb.toString()
  }

  @Test(timeout = 20000L)
  fun `navigating from home attaches webview and starts loading url`() {
    composeRule.waitForIdle()
    val vmProvider = androidx.lifecycle.ViewModelProvider(composeRule.activity)
    val vm = vmProvider[com.example.ui.BrowserViewModel::class.java]
    composeRule.runOnUiThread {
      vm.navigateTo("https://example.com")
    }
    composeRule.waitForIdle()
    composeRule.mainClock.advanceTimeBy(50L)
    org.robolectric.shadows.ShadowLooper.idleMainLooper()
    composeRule.waitForIdle()
    org.robolectric.shadows.ShadowLooper.idleMainLooper()

    val activeTab = vm.uiState.value.activeTab
    assertFalse("Tab should not be home: $activeTab", activeTab.isHome)
    val webView = vm.webViewPool.getExisting(activeTab.id)
    val tree = dumpTree(composeRule.activity.window.decorView)
    assertTrue(
      "WebView must be created; lifecycle=${composeRule.activity.lifecycle.currentState}, url=${activeTab.url}\n$tree",
      webView != null
    )
    val wv = webView as WebView
    assertFalse(
      "Pending URL should have flushed to WebView; attached=${wv.isAttachedToWindow}, size=${wv.width}x${wv.height}\n$tree",
      vm.hasPendingWebViewLoad(activeTab.id)
    )
    val shadowWebView = Shadows.shadowOf(wv)
    assertEquals("https://example.com", shadowWebView.lastLoadedUrl)
  }
}
