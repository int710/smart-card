package com.example.kiosksmc.app.contract

interface LockerActions {
    fun login(username: String, password: String, remember: Boolean)

    fun changePassword(currentPassword: String, newPassword: String, confirmation: String) {}

    fun refresh()

    fun logout()

    fun navigate(destination: Destination)

    fun selectCard(id: String)

    fun setFilter(filter: HistoryFilter)

    fun loadMore()

    fun toggleBalance()

    fun changeServer(address: String)

    fun createTopup(amount: Long, requestKey: String) {}

    fun refreshTopup(id: String) {}

    fun showCheckout(id: String) {}

    fun dismissCheckout() {}
}
