package com.example.kiosksmc

import com.example.kiosksmc.app.LockerViewModel
import com.example.kiosksmc.app.contract.Destination
import com.example.kiosksmc.app.data.AccountRepository
import com.example.kiosksmc.app.data.AccountSnapshot
import com.example.kiosksmc.core.network.ApiFailure
import com.example.kiosksmc.features.card.domain.CardOperation
import com.example.kiosksmc.features.card.domain.LockerCard
import com.example.kiosksmc.features.card.domain.OperationsPage
import com.example.kiosksmc.features.payment.domain.TopupOrder
import com.example.kiosksmc.features.user.domain.UserProfile
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LockerViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val profile = UserProfile("HS1", "Nguyễn An", "", "", "", "", "an")

    private fun card(id: String, deletedAt: String? = null) =
        LockerCard(id, "HS1", "Nguyễn An", "", "", "", "", "ACTIVE", 123_000L, null, deletedAt)

    private fun operation(id: String, type: String = "TOPUP") =
        CardOperation(id, type, "SUCCEEDED", 1000, null, null, null, null)

    private inner class FakeRepository : AccountRepository {
        override val serverUrl = "https://locker.test/"
        var expired = false
        var operationDelay = 0L
        var loggedOut = false
        var topupCalls = 0
        var topupDelay = 0L
        var mustChangePassword = false
        var passwordChangeCalls = 0

        override suspend fun restore() = true

        override suspend fun login(username: String, password: String, remember: Boolean) =
            profile.copy(passwordChangeRequired = mustChangePassword)

        override suspend fun changePassword(currentPassword: String, newPassword: String): UserProfile {
            passwordChangeCalls++
            mustChangePassword = false
            return profile
        }

        override suspend fun snapshot(): AccountSnapshot {
            if (expired) throw ApiFailure(401, "Phiên hết hạn")
            if (mustChangePassword) return AccountSnapshot(profile.copy(passwordChangeRequired = true), emptyList())
            return AccountSnapshot(
                profile,
                listOf(card("KOS001"), card("KOS002"), card("KOS003", "2026-01-01T00:00:00Z")),
            )
        }

        override suspend fun operations(cardId: String, page: Int): OperationsPage {
            delay(operationDelay)
            return when (page) {
                0 -> OperationsPage(listOf(operation("$cardId-1", "PIN_CHANGE")), 0, 2, 2)
                else ->
                    OperationsPage(
                        listOf(operation("$cardId-1", "PIN_CHANGE"), operation("$cardId-2")),
                        1,
                        2,
                        2,
                    )
            }
        }

        override suspend fun logout() {
            loggedOut = true
        }

        override suspend fun changeServer(address: String) {}

        override suspend fun createTopup(
            cardId: String,
            amount: Long,
            requestKey: String,
        ): TopupOrder {
            topupCalls++
            delay(topupDelay)
            return TopupOrder(requestKey, cardId, amount, "PAID", "WAITING", null)
        }
    }

    @Test
    fun keepsArchivedCardsAndLoadsMoreEvenWhenFilterInitiallyEmpty() =
        runTest(dispatcher) {
            val model = LockerViewModel(FakeRepository())
            advanceUntilIdle()
            assertEquals(3, model.state.value.cards.size)
            assertTrue(model.state.value.visibleOperations.isEmpty())
            assertEquals(2, model.state.value.totalPages)
            model.loadMore()
            advanceUntilIdle()
            assertEquals(2, model.state.value.operations.size)
            assertEquals("KOS001-2", model.state.value.visibleOperations.single().id)
        }

    @Test
    fun duplicatePaymentClickCreatesOneOrderAndLeavesChipBalanceUnchanged() =
        runTest(dispatcher) {
            val repo = FakeRepository()
            val model = LockerViewModel(repo)
            advanceUntilIdle()
            repo.topupDelay = 1000
            model.createTopup(100000, "same")
            model.createTopup(100000, "same")
            advanceUntilIdle()
            assertEquals(1, repo.topupCalls)
            assertEquals(123000L, model.state.value.selectedCard?.balance)
            assertEquals("WAITING", model.state.value.topups.single().creditStatus)
            assertFalse(model.state.value.paymentBusy)
        }

    @Test
    fun logoutCancelsPaymentAndClearsPendingOrders() =
        runTest(dispatcher) {
            val repo = FakeRepository()
            val model = LockerViewModel(repo)
            advanceUntilIdle()
            repo.topupDelay = 2000
            model.createTopup(100000, "pending")
            runCurrent()
            model.logout()
            advanceUntilIdle()
            assertFalse(model.state.value.authenticated)
            assertTrue(model.state.value.topups.isEmpty())
            assertFalse(model.state.value.paymentBusy)
        }

    @Test
    fun cardSwitchDiscardsPreviousCardsDelayedHistory() =
        runTest(dispatcher) {
            val repo = FakeRepository()
            val model = LockerViewModel(repo)
            advanceUntilIdle()
            repo.operationDelay = 2000
            model.selectCard("KOS002")
            runCurrent()
            model.selectCard("KOS003")
            advanceUntilIdle()
            assertEquals("KOS003", model.state.value.selectedCardId)
            assertTrue(model.state.value.operations.all { it.id.startsWith("KOS003") })
        }

    @Test
    fun restoredTemporarySessionStaysAtPasswordGateUntilSuccessfulChange() =
        runTest(dispatcher) {
            val repo = FakeRepository().apply { mustChangePassword = true }
            val model = LockerViewModel(repo)
            advanceUntilIdle()
            assertTrue(model.state.value.profile!!.passwordChangeRequired)
            assertTrue(model.state.value.cards.isEmpty())
            model.changePassword("temporary-pass", "short", "short")
            advanceUntilIdle()
            assertEquals(0, repo.passwordChangeCalls)
            model.changePassword("temporary-pass", "New-Password-2026", "different")
            advanceUntilIdle()
            assertEquals(0, repo.passwordChangeCalls)
            model.changePassword("temporary-pass", "New-Password-2026", "New-Password-2026")
            advanceUntilIdle()
            assertEquals(1, repo.passwordChangeCalls)
            assertFalse(model.state.value.profile!!.passwordChangeRequired)
            assertTrue(model.state.value.cards.isNotEmpty())
            assertNull(model.state.value.error)
        }

    @Test
    fun firstLoginWithTemporaryPasswordDoesNotLoadCards() =
        runTest(dispatcher) {
            val repo = FakeRepository()
            val model = LockerViewModel(repo)
            advanceUntilIdle()
            model.logout()
            advanceUntilIdle()
            repo.mustChangePassword = true
            model.login("auto-user", "temporary-pass", true)
            advanceUntilIdle()
            assertTrue(model.state.value.authenticated)
            assertTrue(model.state.value.profile!!.passwordChangeRequired)
            assertTrue(model.state.value.cards.isEmpty())
        }

    @Test
    fun unauthorizedRefreshClearsEveryPrivateScreen() =
        runTest(dispatcher) {
            val repo = FakeRepository()
            val model = LockerViewModel(repo)
            advanceUntilIdle()
            model.navigate(Destination.PROFILE)
            repo.expired = true
            model.refresh()
            advanceUntilIdle()
            assertFalse(model.state.value.authenticated)
            assertNull(model.state.value.profile)
            assertTrue(model.state.value.cards.isEmpty())
            assertTrue(model.state.value.operations.isEmpty())
            assertEquals("Phiên hết hạn", model.state.value.loginError)
        }

    @Test
    fun logoutDuringLoadCannotRestorePrivateData() =
        runTest(dispatcher) {
            val repo = FakeRepository()
            val model = LockerViewModel(repo)
            advanceUntilIdle()
            repo.operationDelay = 2000
            model.selectCard("KOS002")
            runCurrent()
            model.logout()
            advanceUntilIdle()
            assertTrue(repo.loggedOut)
            assertFalse(model.state.value.authenticated)
            assertTrue(model.state.value.operations.isEmpty())
            assertFalse(model.state.value.submitting)
        }
}
