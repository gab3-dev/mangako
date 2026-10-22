package com.gabedev.mangako.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gabedev.mangako.data.repository.ShoppingRepository
import io.mockk.mockk
import kotlinx.coroutines.cancel
import kotlin.test.assertFailsWith
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingOffersViewModelFactoryTest {
    private var viewModel: ShoppingOffersViewModel? = null

    @After
    fun tearDown() {
        viewModel?.viewModelScope?.cancel()
    }

    @Test
    fun `create returns a shopping offers view model`() {
        val factory = ShoppingOffersViewModelFactory(mockk<ShoppingRepository>())

        viewModel = factory.create(ShoppingOffersViewModel::class.java)

        assertTrue(viewModel is ShoppingOffersViewModel)
    }

    @Test
    fun `create rejects an unknown view model type`() {
        val factory = ShoppingOffersViewModelFactory(mockk<ShoppingRepository>())

        assertFailsWith<IllegalArgumentException> {
            factory.create(UnknownViewModel::class.java)
        }
    }

    private class UnknownViewModel : ViewModel()
}
