package com.cubescrambler.app.testing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.TestScope
import org.junit.rules.TemporaryFolder

/**
 * In-memory [DataStore] test double supporting mutex-serialized writes, write/post-commit gates,
 * delayed initial reads, simulated read/write failures, update counting, and external emissions.
 */
class FakePreferencesDataStore(
  initial: Preferences = emptyPreferences(),
  var failWrites: Boolean = false,
  private val readException: Throwable? = null,
  private val initialReadGate: CompletableDeferred<Preferences>? = null,
) : DataStore<Preferences> {
  private val mutex = Mutex()
  private val state = MutableStateFlow(initial)
  private val writeGates = ArrayDeque<CompletableDeferred<Unit>>()
  private val postCommitGates = ArrayDeque<CompletableDeferred<Unit>>()
  private val _updateCount = AtomicInteger(0)
  private var initialized: Boolean = initialReadGate == null

  val updateCount: Int
    get() = _updateCount.get()

  override val data: Flow<Preferences> =
    when {
      initialReadGate == null && readException == null -> state
      else ->
        flow {
          ensureInitialized()
          if (readException != null) throw readException
          emitAll(state)
        }
    }

  fun setExternalPreferences(preferences: Preferences) {
    initialized = true
    state.value = preferences
  }

  fun enqueueWriteGate(): CompletableDeferred<Unit> =
    CompletableDeferred<Unit>().also(writeGates::addLast)

  fun enqueuePostCommitGate(): CompletableDeferred<Unit> =
    CompletableDeferred<Unit>().also(postCommitGates::addLast)

  override suspend fun updateData(
    transform: suspend (t: Preferences) -> Preferences,
  ): Preferences {
    ensureInitialized()
    var postCommitGate: CompletableDeferred<Unit>? = null
    val updated = mutex.withLock {
      writeGates.removeFirstOrNull()?.await()
      _updateCount.incrementAndGet()
      if (failWrites) throw IOException("simulated disk failure")
      val next = transform(state.value)
      state.value = next
      postCommitGate = postCommitGates.removeFirstOrNull()
      next
    }
    postCommitGate?.await()
    return updated
  }

  private suspend fun ensureInitialized() {
    val gate = initialReadGate ?: return
    val initialPrefs = gate.await()
    mutex.withLock {
      if (!initialized) {
        state.value = initialPrefs
        initialized = true
      }
    }
  }
}

/** [DataStore] decorator that counts [updateData] invocations against a backing [delegate]. */
class CountingPreferencesDataStore(
  private val delegate: DataStore<Preferences>,
) : DataStore<Preferences> by delegate {
  private val _updateCount = AtomicInteger(0)

  val updateCount: Int
    get() = _updateCount.get()

  fun resetUpdateCount() {
    _updateCount.set(0)
  }

  override suspend fun updateData(
    transform: suspend (t: Preferences) -> Preferences,
  ): Preferences {
    _updateCount.incrementAndGet()
    return delegate.updateData(transform)
  }
}

/** Creates a real file-backed [DataStore] scoped to [TestScope.backgroundScope]. */
fun TestScope.createFilePreferencesDataStore(
  tempFolder: TemporaryFolder,
  fileName: String = "test_settings.preferences_pb",
): DataStore<Preferences> =
  PreferenceDataStoreFactory.create(
    scope = backgroundScope,
    produceFile = { File(tempFolder.root, fileName) },
  )
