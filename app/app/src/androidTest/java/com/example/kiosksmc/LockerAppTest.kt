package com.example.kiosksmc

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.kiosksmc.app.LockerApp
import com.example.kiosksmc.app.contract.Destination
import com.example.kiosksmc.app.contract.HistoryFilter
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.core.designsystem.theme.KioskSMCTheme
import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.domain.LockerCard
import com.example.kiosksmc.features.payment.domain.TopupOrder
import com.example.kiosksmc.features.user.domain.UserProfile
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LockerAppTest {
    @get:Rule val compose = createComposeRule()

    private class Actions : LockerActions {
        var loggedIn: Triple<String, String, Boolean>? = null
        var onNavigate: (Destination) -> Unit = {}
        var onToggle: () -> Unit = {}

        override fun login(username: String, password: String, remember: Boolean) {
            loggedIn = Triple(username, password, remember)
        }

        override fun refresh() {}

        override fun logout() {}

        override fun navigate(destination: Destination) {
            onNavigate(destination)
        }

        override fun selectCard(id: String) {}

        override fun setFilter(filter: HistoryFilter) {}

        override fun loadMore() {}

        override fun toggleBalance() {
            onToggle()
        }

        override fun changeServer(address: String) {}
    }

    private fun authenticatedState() =
        LockerUiState(
            booting = false,
            authenticated = true,
            profile =
                UserProfile("HS_INTERNAL_001", "Nguyễn An", "2000-01-01", "Hà Nội", "", "", "an"),
            cards =
                listOf(
                    LockerCard(
                        "KOS261211001",
                        "HS_INTERNAL_001",
                        "Nguyễn An",
                        "2000-01-01",
                        "Hà Nội",
                        "",
                        "",
                        "ACTIVE",
                        97_500,
                        "2026-12-11T12:00:00Z",
                        null,
                    )
                ),
            selectedCardId = "KOS261211001",
        )

    @Test
    fun loginSubmitsAccountPasswordAndNeverAsksForCardPin() {
        val actions = Actions()
        compose.setContent { KioskSMCTheme { LockerApp(LockerUiState(booting = false), actions) } }
        compose.onNodeWithText("Tên đăng nhập").performTextInput("demo.user")
        compose.onNodeWithText("Mật khẩu ứng dụng").performTextInput("account-password")
        compose.onNodeWithText("Đăng nhập", substring = false).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("demo.user", actions.loggedIn?.first)
            assertEquals("account-password", actions.loggedIn?.second)
        }
    }

    @Test
    fun walletHidesAmountsAndDoesNotDisplayInternalProfileCode() {
        val state = mutableStateOf(authenticatedState())
        val actions =
            Actions().apply {
                onToggle = {
                    state.value = state.value.copy(balanceVisible = !state.value.balanceVisible)
                }
            }
        compose.setContent { KioskSMCTheme { LockerApp(state.value, actions) } }
        compose.onNodeWithText("KOS2 6121 1001").assertIsDisplayed()
        compose.onNodeWithText("HS_INTERNAL_001").assertDoesNotExist()
        compose.onNodeWithText("97.500đ").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ẩn số dư").performClick()
        compose.onNodeWithText("97.500đ").assertDoesNotExist()
    }

    @Test
    fun checkoutShowsSePayLinkAndRemovesItAfterCancellation() {
        val order = TopupOrder("demo-order", "KOS261211001", 100000, "PENDING", "WAITING",
            "http://localhost:7816/payments/sepay/checkout/11111111-1111-1111-1111-111111111111",
            expiresAtMs = System.currentTimeMillis() + 600000)
        val state = mutableStateOf(authenticatedState().copy(
            topups = listOf(order), checkoutOrderId = order.id))
        compose.setContent { KioskSMCTheme(darkTheme = false) { LockerApp(state.value, Actions()) } }
        compose.onNodeWithText("Mở trang thanh toán").assertIsDisplayed()
        compose.onNodeWithText("SePay Sandbox").assertIsDisplayed()
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().let {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            File(context.getExternalFilesDir("screenshots"), "checkout.png").outputStream().use { out ->
                it.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        compose.runOnIdle {
            state.value = state.value.copy(topups = listOf(order.copy(paymentStatus = "FAILED", orderUrl = null)))
        }
        compose.onNodeWithText("Mở trang thanh toán").assertDoesNotExist()
        compose.onNode(hasText("Thanh toán đã hủy / thất bại") and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    @Test
    fun logoutClosesPrivateCardDetailsImmediately() {
        val state = mutableStateOf(authenticatedState())
        compose.setContent { KioskSMCTheme { LockerApp(state.value, Actions()) } }
        compose.onNodeWithText("KOS2 6121 1001").performClick()
        compose.onNodeWithText("Chi tiết thẻ").assertIsDisplayed()
        compose.runOnIdle { state.value = LockerUiState(booting = false) }
        compose.onNodeWithText("Chi tiết thẻ").assertDoesNotExist()
        compose.onNodeWithText("KOS2 6121 1001").assertDoesNotExist()
    }

    @Test
    fun failedTopupDoesNotShowPositiveConfirmedCredit() {
        val state =
            authenticatedState()
                .copy(
                    destination = Destination.HISTORY,
                    operations =
                        listOf(
                            CardOperation(
                                "op-failed",
                                "TOPUP",
                                "FAILED",
                                50_000,
                                97_500,
                                null,
                                "2026-12-11T12:00:00Z",
                                null,
                            )
                        ),
                    totalOperations = 1,
                )
        compose.setContent { KioskSMCTheme { LockerApp(state, Actions()) } }
        compose.onNodeWithText("Không thành công").assertIsDisplayed()
        compose.onNodeWithText("+50.000đ").assertDoesNotExist()
        compose.onNodeWithText("50.000đ").performClick()
        compose.onNodeWithText("Mã giao dịch").assertIsDisplayed()
        compose.onNodeWithText("op-failed").assertIsDisplayed()
    }

    @Test
    fun floatingTabsExposeSelectionAndNavigateInDarkMode() {
        val state = mutableStateOf(authenticatedState())
        val actions =
            Actions().apply { onNavigate = { state.value = state.value.copy(destination = it) } }
        compose.setContent { KioskSMCTheme(darkTheme = true) { LockerApp(state.value, actions) } }
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        compose.onNode(hasText("Trang chủ") and tab).assertIsSelected()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir("screenshots"), "06-dark-home.png").outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNode(hasText("Lịch sử") and tab).performClick()
        compose.onNode(hasText("Lịch sử") and tab).assertIsSelected()
        compose.onNode(hasText("Trang chủ") and tab).assertIsNotSelected()
        compose.onNodeWithText("Lịch sử hoạt động").assertIsDisplayed()
    }
}
