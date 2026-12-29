package com.cubescrambler.app.testing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * JUnit [TestWatcher] that installs a [StandardTestDispatcher] as `Dispatchers.Main` for each test
 * and clears all tracked [ViewModelStore] instances during teardown.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTestRule(
  val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
  private val stores = mutableListOf<ViewModelStore>()

  override fun starting(description: Description) {
    Dispatchers.setMain(dispatcher)
  }

  override fun finished(description: Description) {
    try {
      stores.forEach { it.clear() }
      stores.clear()
    } finally {
      Dispatchers.resetMain()
    }
  }

  fun newStore(): ViewModelStore = ViewModelStore().also(stores::add)

  inline fun <reified VM : ViewModel> createWithStore(
    factory: ViewModelProvider.Factory,
  ): Pair<VM, ViewModelStore> {
    val store = newStore()
    return ViewModelProvider(store, factory)[VM::class.java] to store
  }

  inline fun <reified VM : ViewModel> createWithStore(
    crossinline builder: () -> VM,
  ): Pair<VM, ViewModelStore> {
    val factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = builder() as T
      }
    return createWithStore(factory)
  }

  inline fun <reified VM : ViewModel> create(factory: ViewModelProvider.Factory): VM =
    createWithStore<VM>(factory).first

  inline fun <reified VM : ViewModel> create(crossinline builder: () -> VM): VM =
    createWithStore(builder).first
}
