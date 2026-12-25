package com.example.kiosksmc

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.kiosksmc.app.data.remote.LockerApi
import com.example.kiosksmc.core.session.SecureSessionStorage
import java.io.File
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveAppFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun actualAccountCanUseAllFourTabsAndLogout() {
        val args = InstrumentationRegistry.getArguments()
        val username = args.getString("lockerUsername")
        val password = args.getString("lockerPassword")
        assumeTrue(
            "Live account arguments required",
            !username.isNullOrBlank() && !password.isNullOrBlank(),
        )
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText("Tên đăng nhập").fetchSemanticsNodes().isNotEmpty()
        }
        screenshot("01-login")
        compose.onNodeWithText("Tên đăng nhập").performTextInput(username!!)
        compose.onNodeWithText("Mật khẩu ứng dụng").performTextInput(password!!)
        compose.onNodeWithText("Đăng nhập", substring = false).performScrollTo().performClick()
        compose.waitUntil(40_000) {
            compose.onAllNodesWithText("Ví của bạn").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithContentDescription("Ẩn số dư").fetchSemanticsNodes().isNotEmpty()
        }
        screenshot("02-home")
        compose.onNodeWithText("Thẻ", substring = false).performClick()
        compose.onNodeWithText("Thẻ của tôi").assertIsDisplayed()
        screenshot("03-cards")
        compose.onNodeWithText("Lịch sử", substring = false).performClick()
        compose.onNodeWithText("Lịch sử hoạt động").assertIsDisplayed()
        screenshot("04-history")
        compose.onNodeWithText("Cá nhân", substring = false).performClick()
        compose.onNodeWithText("Hồ sơ tài khoản").assertIsDisplayed()
        screenshot("05-account")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Đăng xuất"))
        compose.onNodeWithText("Đăng xuất", substring = false).performClick()
        compose.onAllNodesWithText("Đăng xuất", substring = false).onLast().performClick()
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText("Tên đăng nhập").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @After
    fun revokeTestSession() {
        val storage =
            com.example.kiosksmc.core.session.SecureSessionStorage(
                InstrumentationRegistry.getInstrumentation().targetContext
            )
        try {
            storage.read()?.let { com.example.kiosksmc.app.data.remote.LockerApi().logout(it) }
        } finally {
            storage.clear()
        }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val output = File(context.getExternalFilesDir("screenshots"), "$name.png")
        output.outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
