package com.gabedev.mangako.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.gabedev.mangako.data.repository.ShoppingRepository

class ShoppingOffersViewModelFactory(
    private val repository: ShoppingRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ShoppingOffersViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ShoppingOffersViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
