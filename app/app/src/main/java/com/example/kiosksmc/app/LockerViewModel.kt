package com.example.kiosksmc.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.kiosksmc.app.contract.Destination
import com.example.kiosksmc.app.contract.HistoryFilter
import com.example.kiosksmc.app.contract.LockerActions
import com.example.kiosksmc.app.contract.LockerUiState
import com.example.kiosksmc.app.data.AccountRepository
import com.example.kiosksmc.core.network.ApiFailure
import com.example.kiosksmc.features.payment.domain.TopupOrder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class LockerViewModel(private val repository: AccountRepository) : ViewModel(), LockerActions {
    private val mutable = MutableStateFlow(LockerUiState(serverUrl = repository.serverUrl))
    val state = mutable.asStateFlow()
    private var accountJob: Job? = null
    private var historyJob: Job? = null
    private var pollJob: Job? = null
    private var paymentJob: Job? = null
    private var epoch = 0L
    private var historyEpoch = 0L
    private var paymentEpoch = 0L

    init {
        accountJob =
            viewModelScope.launch {
                try {
                    val restored = repository.restore()
                    mutable.update { it.copy(booting = false, authenticated = restored) }
                    if (restored) updateSnapshot(epoch)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    mutable.update { it.copy(booting = false, error = e.userMessage()) }
                }
            }
    }

    override fun login(username: String, password: String, remember: Boolean) {
        if (mutable.value.submitting) return
        if (username.isBlank() || password.isEmpty()) {
            mutable.update { it.copy(loginError = "Nhập tài khoản và mật khẩu để tiếp tục.") }
            return
        }
        accountJob?.cancel()
        val captured = ++epoch
        mutable.update { it.copy(submitting = true, loginError = null, error = null) }
        accountJob =
            viewModelScope.launch {
                try {
                    val profile = repository.login(username, password, remember)
                    ensureActive()
                    if (captured != epoch) return@launch
                    mutable.update {
                        it.copy(authenticated = true, profile = profile, submitting = false)
                    }
                    if (!profile.passwordChangeRequired) updateSnapshot(captured)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (captured == epoch)
                        mutable.update { it.copy(submitting = false, loginError = e.userMessage()) }
                }
            }
    }

    override fun refresh() {
        if (!mutable.value.authenticated || accountJob?.isActive == true) return
        val captured = epoch
        accountJob = viewModelScope.launch { updateSnapshot(captured) }
    }

    override fun changePassword(currentPassword: String, newPassword: String, confirmation: String) {
        if (mutable.value.submitting || mutable.value.profile?.passwordChangeRequired != true) return
        val validation = when {
            currentPassword.isEmpty() -> "Nhập mật khẩu tạm được bàn giao."
            newPassword.length !in 10..128 -> "Mật khẩu mới phải có từ 10 đến 128 ký tự."
            newPassword != confirmation -> "Mật khẩu xác nhận không khớp."
            currentPassword == newPassword -> "Mật khẩu mới phải khác mật khẩu tạm."
            else -> null
        }
        if (validation != null) {
            mutable.update { it.copy(error = validation) }
            return
        }
        accountJob?.cancel()
        val captured = epoch
        mutable.update { it.copy(submitting = true, error = null) }
        accountJob = viewModelScope.launch {
            try {
                val profile = repository.changePassword(currentPassword, newPassword)
                ensureActive()
                if (captured != epoch) return@launch
                mutable.update { it.copy(profile = profile, submitting = false) }
                updateSnapshot(captured)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (captured == epoch) {
                    mutable.update { it.copy(submitting = false) }
                    handleFailure(e)
                }
            }
        }
    }

    private suspend fun updateSnapshot(captured: Long) {
        val paymentVersion = paymentEpoch
        mutable.update { it.copy(refreshing = true, error = null) }
        try {
            val snapshot = repository.snapshot()
            currentCoroutineContext().ensureActive()
            if (captured != epoch) return
            val cards = snapshot.cards
            val selected =
                cards.find { it.id == mutable.value.selectedCardId }
                    ?: cards.firstOrNull { it.usable }
                    ?: cards.firstOrNull { it.lifecycle != "REVOKED" }
                    ?: cards.firstOrNull()
            historyJob?.cancel()
            val historyVersion = ++historyEpoch
            mutable.update {
                it.copy(
                    profile = snapshot.profile,
                    cards = cards,
                    topups = if (paymentVersion == paymentEpoch) snapshot.topups else it.topups,
                    selectedCardId = selected?.id,
                    operations =
                        if (it.selectedCardId == selected?.id) it.operations else emptyList(),
                    page = 0,
                    totalPages = 0,
                    totalOperations = 0,
                    loadingMore = false,
                    historyError = null,
                    lastRefreshedAt = System.currentTimeMillis(),
                )
            }
            if (selected != null) updateHistory(selected.id, 0, historyVersion, captured)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (captured == epoch) handleFailure(e)
        } finally {
            if (captured == epoch) mutable.update { it.copy(refreshing = false) }
        }
    }

    override fun selectCard(id: String) {
        if (
            mutable.value.submitting ||
                id == mutable.value.selectedCardId ||
                mutable.value.cards.none { it.id == id }
        )
            return
        accountJob?.cancel()
        historyJob?.cancel()
        val captured = epoch
        val historyVersion = ++historyEpoch
        mutable.update {
            it.copy(
                selectedCardId = id,
                checkoutOrderId = null,
                operations = emptyList(),
                page = 0,
                totalPages = 0,
                totalOperations = 0,
                refreshing = false,
                loadingMore = true,
                historyError = null,
            )
        }
        historyJob = viewModelScope.launch { updateHistory(id, 0, historyVersion, captured) }
    }

    override fun loadMore() {
        val current = mutable.value
        if (
            current.submitting ||
                current.loadingMore ||
                current.refreshing ||
                current.selectedCardId == null ||
                current.page + 1 >= current.totalPages
        )
            return
        val captured = epoch
        val historyVersion = ++historyEpoch
        mutable.update { it.copy(loadingMore = true, historyError = null) }
        historyJob =
            viewModelScope.launch {
                updateHistory(current.selectedCardId, current.page + 1, historyVersion, captured)
            }
    }

    private suspend fun updateHistory(id: String, page: Int, historyVersion: Long, captured: Long) {
        try {
            val result = repository.operations(id, page)
            currentCoroutineContext().ensureActive()
            if (
                captured != epoch ||
                    historyVersion != historyEpoch ||
                    mutable.value.selectedCardId != id
            )
                return
            mutable.update {
                it.copy(
                    operations =
                        (if (page == 0) result.content else it.operations + result.content)
                            .distinctBy { item -> item.id },
                    page = result.page,
                    totalPages = result.totalPages,
                    totalOperations = result.totalElements,
                    historyError = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (captured == epoch && historyVersion == historyEpoch) {
                if (e is ApiFailure && e.status == 401) handleFailure(e)
                else mutable.update { it.copy(historyError = e.userMessage()) }
            }
        } finally {
            if (captured == epoch && historyVersion == historyEpoch)
                mutable.update { it.copy(loadingMore = false) }
        }
    }

    private fun handleFailure(error: Exception) {
        if (error is ApiFailure && error.status == 401) {
            epoch++
            historyEpoch++
            historyJob?.cancel()
            paymentJob?.cancel()
            mutable.value =
                LockerUiState(
                    booting = false,
                    serverUrl = repository.serverUrl,
                    loginError = error.userMessage(),
                )
        } else mutable.update { it.copy(error = error.userMessage()) }
    }

    override fun logout() {
        if (mutable.value.submitting) return
        accountJob?.cancel()
        historyJob?.cancel()
        paymentJob?.cancel()
        epoch++
        historyEpoch++
        mutable.value =
            LockerUiState(booting = false, serverUrl = repository.serverUrl, submitting = true)
        accountJob =
            viewModelScope.launch {
                try {
                    repository.logout()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    mutable.update { it.copy(loginError = e.userMessage()) }
                } finally {
                    mutable.update { it.copy(submitting = false) }
                }
            }
    }

    override fun changeServer(address: String) {
        if (mutable.value.submitting) return
        accountJob?.cancel()
        historyJob?.cancel()
        paymentJob?.cancel()
        val captured = ++epoch
        historyEpoch++
        mutable.update { it.copy(submitting = true) }
        accountJob =
            viewModelScope.launch {
                try {
                    repository.changeServer(address)
                    if (captured == epoch)
                        mutable.value =
                            LockerUiState(booting = false, serverUrl = repository.serverUrl)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (captured == epoch)
                        mutable.update {
                            it.copy(
                                submitting = false,
                                loginError = e.userMessage(),
                                error = e.userMessage(),
                            )
                        }
                }
            }
    }

    override fun navigate(destination: Destination) {
        mutable.update { it.copy(destination = destination) }
    }

    override fun setFilter(filter: HistoryFilter) {
        mutable.update { it.copy(filter = filter) }
    }

    override fun toggleBalance() {
        mutable.update { it.copy(balanceVisible = !it.balanceVisible) }
    }

    override fun createTopup(amount: Long, requestKey: String) {
        val selected = mutable.value.selectedCard ?: return
        if (!selected.usable || amount !in 1_000L..5_000_000L) {
            mutable.update {
                it.copy(
                    paymentError = "Chọn thẻ đang hoạt động và số tiền từ 1.000 đến 5.000.000đ."
                )
            }
            return
        }
        payment(openCheckout = true) { repository.createTopup(selected.id, amount, requestKey) }
    }

    override fun refreshTopup(id: String) {
        payment(openCheckout = true) { repository.refreshTopup(id) }
    }

    override fun showCheckout(id: String) {
        val current = mutable.value
        if (
            current.authenticated &&
                !current.paymentBusy &&
                current.topups.any {
                    it.id == id && it.cardId == current.selectedCardId && it.canOpenCheckout
                }
        ) mutable.update { it.copy(checkoutOrderId = id, paymentError = null) }
    }

    override fun dismissCheckout() {
        mutable.update { it.copy(checkoutOrderId = null) }
    }

    private fun payment(openCheckout: Boolean = false, block: suspend () -> TopupOrder) {
        if (!mutable.value.authenticated || mutable.value.paymentBusy) return
        val captured = epoch
        paymentEpoch++
        mutable.update {
            it.copy(
                paymentBusy = true,
                paymentError = null,
                checkoutOrderId = if (openCheckout) null else it.checkoutOrderId,
            )
        }
        paymentJob =
            viewModelScope.launch {
                try {
                    val order = block()
                    ensureActive()
                    paymentEpoch++
                    if (captured == epoch)
                        mutable.update {
                            it.copy(
                                topups =
                                    listOf(order) +
                                        it.topups.filterNot { old -> old.id == order.id },
                                checkoutOrderId =
                                    if (
                                        openCheckout &&
                                            order.cardId == it.selectedCardId
                                    ) order.id else it.checkoutOrderId,
                            )
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (captured == epoch) {
                        if (e is ApiFailure && e.status == 401) handleFailure(e)
                        else
                            mutable.update {
                                it.copy(
                                    paymentError =
                                        e.userMessage() +
                                            " Kiểm tra danh sách đơn trước khi tạo đơn mới."
                                )
                            }
                    }
                } finally {
                    if (captured == epoch) mutable.update { it.copy(paymentBusy = false) }
                }
            }
    }

    fun setForeground(foreground: Boolean) {
        pollJob?.cancel()
        if (foreground) {
            refresh()
            refreshOpenCheckout()
            pollJob =
                viewModelScope.launch {
                    while (isActive) {
                        delay(30_000)
                        // Keep loaded history pages stable while the owner is reading them.
                        if (
                            mutable.value.destination != Destination.HISTORY &&
                                !mutable.value.submitting
                        )
                            refresh()
                        refreshOpenCheckout()
                    }
                }
        }
    }

    private fun refreshOpenCheckout() {
        val state = mutable.value
        val id = state.checkoutOrderId ?: return
        if (state.destination == Destination.HOME && !state.paymentBusy &&
            state.topups.any {
                it.id == id && it.cardId == state.selectedCardId && it.paymentStatus == "PENDING"
            }
        ) refreshTopup(id)
    }

    private fun Exception.userMessage() =
        message?.takeIf { it.isNotBlank() } ?: "Không thể hoàn tất thao tác. Vui lòng thử lại."
}
