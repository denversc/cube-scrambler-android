package com.cubescrambler.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.cube.Move
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
  @get:Rule val tempFolder = TemporaryFolder()

  private fun TestScope.createDataStore(): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "test_settings.preferences_pb") },
    )

  @Test
  fun emptyDataStoreEmitsExpectedDefaults() = runTest {
    val repository = SettingsRepository(createDataStore())

    val settings = repository.settings.first()

    settings.themeMode shouldBe ThemeMode.SYSTEM
    settings.lastScramble.shouldBeNull()
    settings.scramblerTextScale shouldBe 100
    settings.scramblerCubeViewMode shouldBe ScramblerCubeViewMode.NET
    settings.scramblerCubeStyle shouldBe ScramblerCubeStyle.STICKERED
    settings.algorithmCubeScale shouldBe 100
    settings.algorithmTextScale shouldBe 100
    settings.algOllEdgesCollapsed.shouldBeFalse()
    settings.algOllCornersCollapsed.shouldBeFalse()
    settings.algPllCornersCollapsed.shouldBeFalse()
    settings.algPllEdgesCollapsed.shouldBeFalse()
    settings.timerStartMode shouldBe TimerStartMode.HOLD
    settings.timerHoldTimeMillis shouldBe 800
    settings.timerLayout shouldBe TimerLayout.PADS
    settings.timerRotation shouldBe TimerRotation.DEG_0
    settings.timerDecimals shouldBe 3
    settings.timerShowWhileRunning.shouldBeTrue()
    settings.timerKeepScreenOn.shouldBeTrue()
    settings.timerHapticsEnabled.shouldBeTrue()
  }

  @Test
  fun roundTripsAllEighteenFields() = runTest {
    val dataStore = createDataStore()
    val repository = SettingsRepository(dataStore)
    val scramble =
      listOf(Move.R, Move.U_PRIME, Move.F2, Move.M_PRIME, Move.E2, Move.X, Move.Z_PRIME)

    repository.setThemeMode(ThemeMode.DARK)
    repository.setLastScramble(scramble)
    repository.setScramblerTextScale(75)
    repository.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)
    repository.setScramblerCubeStyle(ScramblerCubeStyle.GHOST)
    repository.setAlgorithmCubeScale(150)
    repository.setAlgorithmTextScale(175)
    repository.setAlgOllEdgesCollapsed(true)
    repository.setAlgOllCornersCollapsed(true)
    repository.setAlgPllCornersCollapsed(true)
    repository.setAlgPllEdgesCollapsed(true)
    repository.setTimerStartMode(TimerStartMode.INSTANT)
    repository.setTimerHoldTimeMillis(1_250)
    repository.setTimerLayout(TimerLayout.MINIMAL)
    repository.setTimerRotation(TimerRotation.DEG_270)
    repository.setTimerDecimals(1)
    repository.setTimerShowWhileRunning(false)
    repository.setTimerKeepScreenOn(false)
    repository.setTimerHapticsEnabled(false)

    val settings = repository.settings.first()
    settings shouldBe
      AppSettings(
        themeMode = ThemeMode.DARK,
        lastScramble = scramble,
        scramblerTextScale = 75,
        scramblerCubeViewMode = ScramblerCubeViewMode.SINGLE_FACE,
        scramblerCubeStyle = ScramblerCubeStyle.GHOST,
        algorithmCubeScale = 150,
        algorithmTextScale = 175,
        algOllEdgesCollapsed = true,
        algOllCornersCollapsed = true,
        algPllCornersCollapsed = true,
        algPllEdgesCollapsed = true,
        timerStartMode = TimerStartMode.INSTANT,
        timerHoldTimeMillis = 1_250,
        timerLayout = TimerLayout.MINIMAL,
        timerRotation = TimerRotation.DEG_270,
        timerDecimals = 1,
        timerShowWhileRunning = false,
        timerKeepScreenOn = false,
        timerHapticsEnabled = false,
      )

    val raw = dataStore.data.first()
    raw[SettingsRepository.Keys.LAST_SCRAMBLE] shouldBe "R U' F2 M' E2 x z'"
    raw[SettingsRepository.Keys.TIMER_ROTATION] shouldBe 270
  }

  @Test
  fun roundTripsAllScramblerCubeViewModes() = runTest {
    val repository = SettingsRepository(createDataStore())
    for (mode in ScramblerCubeViewMode.entries) {
      repository.setScramblerCubeViewMode(mode)
      repository.settings.first().scramblerCubeViewMode shouldBe mode
    }
  }

  @Test
  fun roundTripsAllScramblerCubeStyles() = runTest {
    val repository = SettingsRepository(createDataStore())
    for (style in ScramblerCubeStyle.entries) {
      repository.setScramblerCubeStyle(style)
      repository.settings.first().scramblerCubeStyle shouldBe style
    }
  }

  @Test
  fun clampsOutOfRangeValuesOnWrite() = runTest {
    val dataStore = createDataStore()
    val repository = SettingsRepository(dataStore)

    repository.setScramblerTextScale(10)
    repository.setAlgorithmCubeScale(49)
    repository.setAlgorithmTextScale(201)
    repository.setTimerHoldTimeMillis(-500)
    repository.setTimerDecimals(-1)

    val lowRaw = dataStore.data.first()
    lowRaw[SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE] shouldBe AppSettings.MIN_SCALE
    lowRaw[SettingsRepository.Keys.ALGORITHM_CUBE_SCALE] shouldBe AppSettings.MIN_SCALE
    lowRaw[SettingsRepository.Keys.ALGORITHM_TEXT_SCALE] shouldBe AppSettings.MAX_SCALE
    lowRaw[SettingsRepository.Keys.TIMER_HOLD_TIME_MILLIS] shouldBe
      AppSettings.MIN_TIMER_HOLD_TIME_MILLIS
    lowRaw[SettingsRepository.Keys.TIMER_DECIMALS] shouldBe AppSettings.MIN_TIMER_DECIMALS

    repository.setTimerHoldTimeMillis(25_000)
    repository.setTimerDecimals(9)

    val highRaw = dataStore.data.first()
    highRaw[SettingsRepository.Keys.TIMER_HOLD_TIME_MILLIS] shouldBe
      AppSettings.MAX_TIMER_HOLD_TIME_MILLIS
    highRaw[SettingsRepository.Keys.TIMER_DECIMALS] shouldBe AppSettings.MAX_TIMER_DECIMALS
  }

  @Test
  fun clampsPrePopulatedOutOfRangeValuesOnRead() = runTest {
    val dataStore = createDataStore()
    dataStore.edit { prefs ->
      prefs[SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE] = -10
      prefs[SettingsRepository.Keys.ALGORITHM_CUBE_SCALE] = 0
      prefs[SettingsRepository.Keys.ALGORITHM_TEXT_SCALE] = 250
      prefs[SettingsRepository.Keys.TIMER_HOLD_TIME_MILLIS] = 99_999
      prefs[SettingsRepository.Keys.TIMER_DECIMALS] = 42
    }

    val repository = SettingsRepository(dataStore)
    val high = repository.settings.first()
    high.scramblerTextScale shouldBe AppSettings.MIN_SCALE
    high.algorithmCubeScale shouldBe AppSettings.MIN_SCALE
    high.algorithmTextScale shouldBe AppSettings.MAX_SCALE
    high.timerHoldTimeMillis shouldBe AppSettings.MAX_TIMER_HOLD_TIME_MILLIS
    high.timerDecimals shouldBe AppSettings.MAX_TIMER_DECIMALS

    dataStore.edit { prefs ->
      prefs[SettingsRepository.Keys.TIMER_HOLD_TIME_MILLIS] = -1
      prefs[SettingsRepository.Keys.TIMER_DECIMALS] = -5
    }

    val low = repository.settings.first()
    low.timerHoldTimeMillis shouldBe AppSettings.MIN_TIMER_HOLD_TIME_MILLIS
    low.timerDecimals shouldBe AppSettings.MIN_TIMER_DECIMALS
  }

  @Test
  fun fallsBackToDefaultsForInvalidRawPreferenceValues() = runTest {
    val dataStore = createDataStore()
    dataStore.edit { prefs ->
      prefs[SettingsRepository.Keys.THEME_MODE] = "SEPIA"
      prefs[SettingsRepository.Keys.SCRAMBLER_CUBE_VIEW_MODE] = "ISOMETRIC"
      prefs[SettingsRepository.Keys.SCRAMBLER_CUBE_STYLE] = "HOLOGRAM"
      prefs[SettingsRepository.Keys.TIMER_START_MODE] = "VOICE"
      prefs[SettingsRepository.Keys.TIMER_LAYOUT] = "COMPACT"
      prefs[SettingsRepository.Keys.TIMER_ROTATION] = 45
      prefs[SettingsRepository.Keys.LAST_SCRAMBLE] = "R INVALID U"
    }

    val repository = SettingsRepository(dataStore)
    val invalid = repository.settings.first()
    invalid.themeMode shouldBe ThemeMode.SYSTEM
    invalid.scramblerCubeViewMode shouldBe ScramblerCubeViewMode.NET
    invalid.scramblerCubeStyle shouldBe ScramblerCubeStyle.STICKERED
    invalid.timerStartMode shouldBe TimerStartMode.HOLD
    invalid.timerLayout shouldBe TimerLayout.PADS
    invalid.timerRotation shouldBe TimerRotation.DEG_0
    invalid.lastScramble.shouldBeNull()

    dataStore.edit { prefs -> prefs[SettingsRepository.Keys.TIMER_LAYOUT] = "AUTO" }
    repository.settings.first().timerLayout shouldBe TimerLayout.PADS

    dataStore.edit { prefs -> prefs[SettingsRepository.Keys.LAST_SCRAMBLE] = "   \t  " }
    repository.settings.first().lastScramble.shouldBeNull()
  }

  @Test
  fun setLastScrambleNullOrEmptyClearsStoredValue() = runTest {
    val dataStore = createDataStore()
    val repository = SettingsRepository(dataStore)

    repository.setLastScramble(listOf(Move.R, Move.U))
    repository.settings.first().lastScramble shouldBe listOf(Move.R, Move.U)

    repository.setLastScramble(null)
    repository.settings.first().lastScramble.shouldBeNull()
    dataStore.data.first().contains(SettingsRepository.Keys.LAST_SCRAMBLE).shouldBeFalse()

    repository.setLastScramble(listOf(Move.L2))
    repository.settings.first().lastScramble shouldBe listOf(Move.L2)

    repository.setLastScramble(emptyList())
    repository.settings.first().lastScramble.shouldBeNull()
    dataStore.data.first().contains(SettingsRepository.Keys.LAST_SCRAMBLE).shouldBeFalse()
  }

  @Test
  fun resetToDefaultsResetsAllSettingsAtomicallyAndReturnsPreResetSnapshot() = runTest {
    val backingStore = createDataStore()
    var updateDataCalls = 0
    val countingStore =
      object : DataStore<Preferences> by backingStore {
        override suspend fun updateData(
          transform: suspend (t: Preferences) -> Preferences,
        ): Preferences {
          updateDataCalls++
          return backingStore.updateData(transform)
        }
      }
    val repository = SettingsRepository(countingStore)
    val scramble = listOf(Move.F, Move.B_PRIME, Move.D2)
    val expectedBeforeReset =
      AppSettings(
        themeMode = ThemeMode.LIGHT,
        lastScramble = scramble,
        scramblerTextScale = 60,
        scramblerCubeViewMode = ScramblerCubeViewMode.SINGLE_FACE,
        algorithmCubeScale = 70,
        algorithmTextScale = 190,
        algOllEdgesCollapsed = true,
        algOllCornersCollapsed = true,
        algPllCornersCollapsed = true,
        algPllEdgesCollapsed = true,
        timerStartMode = TimerStartMode.INSTANT,
        timerHoldTimeMillis = 0,
        timerLayout = TimerLayout.MINIMAL,
        timerRotation = TimerRotation.DEG_180,
        timerDecimals = 0,
        timerShowWhileRunning = false,
        timerKeepScreenOn = false,
        timerHapticsEnabled = false,
      )

    repository.setThemeMode(ThemeMode.LIGHT)
    repository.setLastScramble(scramble)
    repository.setScramblerTextScale(60)
    repository.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)
    repository.setAlgorithmCubeScale(70)
    repository.setAlgorithmTextScale(190)
    repository.setAlgOllEdgesCollapsed(true)
    repository.setAlgOllCornersCollapsed(true)
    repository.setAlgPllCornersCollapsed(true)
    repository.setAlgPllEdgesCollapsed(true)
    repository.setTimerStartMode(TimerStartMode.INSTANT)
    repository.setTimerHoldTimeMillis(0)
    repository.setTimerLayout(TimerLayout.MINIMAL)
    repository.setTimerRotation(TimerRotation.DEG_180)
    repository.setTimerDecimals(0)
    repository.setTimerShowWhileRunning(false)
    repository.setTimerKeepScreenOn(false)
    repository.setTimerHapticsEnabled(false)

    updateDataCalls = 0
    val previous = repository.resetToDefaults()

    updateDataCalls shouldBe 1
    previous shouldBe expectedBeforeReset
    repository.settings.first() shouldBe AppSettings(lastScramble = scramble)
  }

  @Test
  fun restoreSettingsRestoresAllNonScrambleFieldsAtomicallyAndPreservesLastScramble() = runTest {
    val backingStore = createDataStore()
    var updateDataCalls = 0
    val countingStore =
      object : DataStore<Preferences> by backingStore {
        override suspend fun updateData(
          transform: suspend (t: Preferences) -> Preferences,
        ): Preferences {
          updateDataCalls++
          return backingStore.updateData(transform)
        }
      }
    val repository = SettingsRepository(countingStore)
    val currentScramble = listOf(Move.U, Move.R_PRIME, Move.F2)
    val snapshotScramble = listOf(Move.L, Move.D)
    repository.setLastScramble(currentScramble)

    val snapshot =
      AppSettings(
        themeMode = ThemeMode.DARK,
        lastScramble = snapshotScramble,
        scramblerTextScale = 75,
        scramblerCubeViewMode = ScramblerCubeViewMode.SINGLE_FACE,
        algorithmCubeScale = 150,
        algorithmTextScale = 175,
        algOllEdgesCollapsed = true,
        algOllCornersCollapsed = true,
        algPllCornersCollapsed = true,
        algPllEdgesCollapsed = true,
        timerStartMode = TimerStartMode.INSTANT,
        timerHoldTimeMillis = 1_500,
        timerLayout = TimerLayout.MINIMAL,
        timerRotation = TimerRotation.DEG_90,
        timerDecimals = 2,
        timerShowWhileRunning = false,
        timerKeepScreenOn = false,
        timerHapticsEnabled = false,
      )

    updateDataCalls = 0
    repository.restoreSettings(snapshot)

    updateDataCalls shouldBe 1
    repository.settings.first() shouldBe snapshot.copy(lastScramble = currentScramble)
  }

  @Test
  fun restoreSettingsPreservesNullLastScramble() = runTest {
    val dataStore = createDataStore()
    val repository = SettingsRepository(dataStore)
    val snapshot =
      AppSettings(
        themeMode = ThemeMode.LIGHT,
        lastScramble = listOf(Move.R, Move.U),
        scramblerTextScale = 150,
      )

    repository.restoreSettings(snapshot)

    repository.settings.first() shouldBe snapshot.copy(lastScramble = null)
    dataStore.data.first().contains(SettingsRepository.Keys.LAST_SCRAMBLE).shouldBeFalse()
  }

  @Test
  fun restoreSettingsClampsOutOfRangeFields() = runTest {
    val dataStore = createDataStore()
    val repository = SettingsRepository(dataStore)

    repository.restoreSettings(
      AppSettings(
        scramblerTextScale = 10,
        algorithmCubeScale = -5,
        algorithmTextScale = 250,
        timerHoldTimeMillis = -100,
        timerDecimals = -2,
      ),
    )

    val lowRaw = dataStore.data.first()
    lowRaw[SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE] shouldBe AppSettings.MIN_SCALE
    lowRaw[SettingsRepository.Keys.ALGORITHM_CUBE_SCALE] shouldBe AppSettings.MIN_SCALE
    lowRaw[SettingsRepository.Keys.ALGORITHM_TEXT_SCALE] shouldBe AppSettings.MAX_SCALE
    lowRaw[SettingsRepository.Keys.TIMER_HOLD_TIME_MILLIS] shouldBe
      AppSettings.MIN_TIMER_HOLD_TIME_MILLIS
    lowRaw[SettingsRepository.Keys.TIMER_DECIMALS] shouldBe AppSettings.MIN_TIMER_DECIMALS

    repository.restoreSettings(
      AppSettings(
        timerHoldTimeMillis = 99_999,
        timerDecimals = 99,
      ),
    )

    val highRaw = dataStore.data.first()
    highRaw[SettingsRepository.Keys.TIMER_HOLD_TIME_MILLIS] shouldBe
      AppSettings.MAX_TIMER_HOLD_TIME_MILLIS
    highRaw[SettingsRepository.Keys.TIMER_DECIMALS] shouldBe AppSettings.MAX_TIMER_DECIMALS
  }

  @Test
  fun ioExceptionDuringReadEmitsDefaultSettings() = runTest {
    val failingDataStore =
      object : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("disk read failure") }

        override suspend fun updateData(
          transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = transform(emptyPreferences())
      }

    val repository = SettingsRepository(failingDataStore)
    repository.settings.first() shouldBe AppSettings()
  }

  @Test
  fun nonIoExceptionDuringReadIsRethrown() = runTest {
    val failingDataStore =
      object : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow {
          throw IllegalStateException("unexpected read failure")
        }

        override suspend fun updateData(
          transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = transform(emptyPreferences())
      }

    val repository = SettingsRepository(failingDataStore)
    shouldThrow<IllegalStateException> { repository.settings.first() }
  }

  @Test
  fun corruptPreferencesFileRecoversToDefaultSettings() = runTest {
    val file = File(tempFolder.root, "corrupt_settings.preferences_pb")
    file.writeBytes(byteArrayOf(0xFF.toByte(), 0x00, 0xFE.toByte(), 0x42))
    val dataStore =
      PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = backgroundScope,
        produceFile = { file },
      )

    val repository = SettingsRepository(dataStore)
    repository.settings.first() shouldBe AppSettings()
  }

  @Test
  fun timerRotationFromDegreesOrDefaultMapsAllValidAngles() {
    TimerRotation.fromDegreesOrDefault(0) shouldBe TimerRotation.DEG_0
    TimerRotation.fromDegreesOrDefault(90) shouldBe TimerRotation.DEG_90
    TimerRotation.fromDegreesOrDefault(180) shouldBe TimerRotation.DEG_180
    TimerRotation.fromDegreesOrDefault(270) shouldBe TimerRotation.DEG_270
    TimerRotation.fromDegreesOrDefault(360) shouldBe TimerRotation.DEG_0
  }

  @Test
  fun userSettingKeysPlusLastScrambleCoversEveryDeclaredPreferenceKey() {
    val declaredKeys =
      SettingsRepository.Keys::class
        .java
        .declaredMethods
        .filter { method ->
          method.parameterCount == 0 &&
            Preferences.Key::class.java.isAssignableFrom(method.returnType)
        }
        .map { method -> method.invoke(SettingsRepository.Keys) as Preferences.Key<*> }
        .toSet()

    val userKeys = SettingsRepository.Keys.USER_SETTING_KEYS
    userKeys.toSet().size shouldBe userKeys.size
    (SettingsRepository.Keys.LAST_SCRAMBLE in userKeys).shouldBeFalse()
    (userKeys.toSet() + SettingsRepository.Keys.LAST_SCRAMBLE) shouldBe declaredKeys
  }
}
