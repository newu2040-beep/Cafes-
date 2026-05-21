package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CafeViewModel(
    private val repository: CafeRepository,
    private val fakePaymentGateway: (Double) -> Boolean = { true }
) : ViewModel() {

    val menuItems = repository.allMenuItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val lowStockItems = repository.lowStockItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val orders = repository.allOrdersWithItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // POS Cart State
    val _cart = MutableStateFlow<Map<MenuItem, Int>>(emptyMap())
    val cart: StateFlow<Map<MenuItem, Int>> = _cart

    val _paymentStatus = MutableStateFlow<PaymentStatus>(PaymentStatus.Idle)
    val paymentStatus: StateFlow<PaymentStatus> = _paymentStatus

    fun addToCart(item: MenuItem) {
        val current = _cart.value.toMutableMap()
        current[item] = current.getOrDefault(item, 0) + 1
        _cart.value = current
    }

    fun removeFromCart(item: MenuItem) {
        val current = _cart.value.toMutableMap()
        val qty = current.getOrDefault(item, 0)
        if (qty > 1) {
            current[item] = qty - 1
        } else {
            current.remove(item)
        }
        _cart.value = current
    }

    fun clearCart() {
        _cart.value = emptyMap()
    }

    fun checkout(successCallback: () -> Unit) {
        viewModelScope.launch {
            _paymentStatus.value = PaymentStatus.Processing
            val items = _cart.value
            val total = items.entries.sumOf { it.key.price * it.value }
            
            // Simulate Payment Gateway delay
            kotlinx.coroutines.delay(1500)
            
            val isSuccess = fakePaymentGateway(total)
            if (isSuccess) {
                // Determine order total and create order
                val order = Order(totalAmount = total, status = "Paid")
                val orderItems = items.map { (menuItem, quantity) ->
                    OrderItem(
                        orderId = 0, // Ignored logic inside repository handles it
                        menuItemId = menuItem.id,
                        quantity = quantity,
                        priceAtTime = menuItem.price
                    )
                }
                repository.createOrder(order, orderItems)
                clearCart()
                _paymentStatus.value = PaymentStatus.Success
                successCallback()
            } else {
                _paymentStatus.value = PaymentStatus.Error("Payment declined by gateway.")
            }
        }
    }

    fun resetPaymentStatus() {
        _paymentStatus.value = PaymentStatus.Idle
    }

    fun addOrUpdateMenuItem(item: MenuItem) {
        viewModelScope.launch {
            repository.addOrUpdateMenuItem(item)
        }
    }

    // Seed mock data
    fun seedData(fallbackImageCoffee: Int, fallbackImagePastry: Int) {
        viewModelScope.launch {
            if (menuItems.value.isEmpty()) {
                val mockData = listOf(
                    MenuItem(name = "Espresso", description = "Strong and bold", price = 3.50, category = "Coffee", stockQuantity = 50, imageRes = fallbackImageCoffee),
                    MenuItem(name = "Latte", description = "Smooth milk coffee", price = 4.50, category = "Coffee", stockQuantity = 30, imageRes = fallbackImageCoffee),
                    MenuItem(name = "Cappuccino", description = "Frothy coffee", price = 4.00, category = "Coffee", stockQuantity = 20, imageRes = fallbackImageCoffee),
                    MenuItem(name = "Croissant", description = "Flaky and buttery", price = 2.50, category = "Pastry", stockQuantity = 10, imageRes = fallbackImagePastry),
                    MenuItem(name = "Blueberry Muffin", description = "Freshly baked", price = 3.00, category = "Pastry", stockQuantity = 15, imageRes = fallbackImagePastry),
                    MenuItem(name = "Green Tea", description = "Calming hot tea", price = 2.00, category = "Tea", stockQuantity = 40, imageRes = null)
                )
                mockData.forEach { repository.addOrUpdateMenuItem(it) }
            }
        }
    }
}

sealed class PaymentStatus {
    object Idle : PaymentStatus()
    object Processing : PaymentStatus()
    object Success : PaymentStatus()
    data class Error(val message: String) : PaymentStatus()
}
