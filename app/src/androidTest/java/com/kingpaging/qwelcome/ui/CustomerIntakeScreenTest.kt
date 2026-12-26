package com.kingpaging.qwelcome.ui

import android.content.Context
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalSoundPlayer
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeSoundPlayer
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.util.WifiQrGenerator
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionUiState
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class CustomerIntakeScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val settingsOpened = AtomicBoolean(false)
    private val keyboardVisible = AtomicBoolean(false)
    private lateinit var appContext: Context
    private lateinit var customerIntakeViewModel: CustomerIntakeViewModel
    private lateinit var templateSelectionViewModel: TemplateSelectionViewModel
    private lateinit var navigator: FakeNavigator
    private lateinit var soundPlayer: FakeSoundPlayer

    @Before
    fun setup() {
        settingsOpened.set(false)
        keyboardVisible.set(false)
        // After a key press from adb, Android gives a cleared focus to the next field, and the keyboard
        // stays open. Technicians use the app by touch.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        // The same window as MainActivity. Without it Android 9 never reports the keyboard to the test.
        composeRule.runOnUiThread {
            composeRule.activity.enableEdgeToEdge()
            composeRule.activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        appContext = ApplicationProvider.getApplicationContext()
        val settingsStore = SettingsStore(appContext)
        customerIntakeViewModel =
            CustomerIntakeViewModel(
                savedStateHandle = SavedStateHandle(),
                settingsStore = settingsStore,
                resourceProvider = AndroidResourceProvider(appContext),
            )
        templateSelectionViewModel =
            TemplateSelectionViewModel(
                settingsStore,
                AndroidResourceProvider(appContext),
            )

        navigator = FakeNavigator()
        soundPlayer = FakeSoundPlayer()
    }

    @After
    fun tearDown() =
        runBlocking {
            if (::appContext.isInitialized) {
                appContext.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
            }
            Unit
        }

    @Test
    fun customerIntake_renders_core_fields_and_actions() {
        setScreenContent()
        val context = appContext

        composeRule
            .onNode(editableFieldWithLabel(context.getString(R.string.label_customer_name)))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.label_customer_phone)).assertIsDisplayed()
        composeRule
            .onNode(editableFieldWithLabel(context.getString(R.string.label_wifi_ssid)))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNode(editableFieldWithLabel(context.getString(R.string.label_wifi_password)))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.content_desc_settings)).assertIsDisplayed()

        assertAllActionsDisplayed()
    }

    @Test
    fun screen_rendersSuppliedStateWithoutViewModels() {
        composeRule.setContent {
            CyberpunkTheme {
                CustomerIntakeScreen(
                    uiState = CustomerIntakeUiState(customerName = "Supplied customer"),
                    formNumber = 0,
                    templateUiState = TemplateSelectionUiState(isLoading = false),
                    snackbarHostState = remember { SnackbarHostState() },
                    formFocusTargets = remember { CustomerFormFocusTargets() },
                    copySuccess = false,
                    actions = noOpCustomerIntakeActions(),
                    onOpenSettings = {},
                    onOpenTemplates = {},
                )
            }
        }

        composeRule.onNodeWithText("Supplied customer").assertIsDisplayed()
    }

    @Test
    fun showQr_needsOnlyTheWifiDetails() {
        setScreenContent()
        val context = appContext
        val ssidLabel = context.getString(R.string.label_wifi_ssid)
        val passwordLabel = context.getString(R.string.label_wifi_password)

        composeRule
            .onNode(editableFieldWithLabel(ssidLabel))
            .performTextInput("Example-Home-5G")
        composeRule.onNodeWithText(context.getString(R.string.action_show_qr)).performClick()
        composeRule.onNode(editableFieldWithLabel(passwordLabel)).assertIsFocused()
        composeRule
            .onNode(editableFieldWithLabel(passwordLabel))
            .performTextInput("password123")

        composeRule.onNodeWithText(context.getString(R.string.action_show_qr)).performClick()
        composeRule.runOnIdle { assertTrue(customerIntakeViewModel.uiState.value.showQrSheet) }
    }

    @Test
    fun advancedWifiOptions_areCollapsedByDefaultAndExpandOnDemand() {
        setScreenContent()
        val context = appContext

        composeRule.onAllNodesWithText(context.getString(R.string.label_hidden_network)).assertCountEquals(0)
        composeRule.onAllNodesWithText(context.getString(R.string.label_wifi_security)).assertCountEquals(0)

        composeRule
            .onNodeWithText(context.getString(R.string.label_advanced_wifi_options))
            .performScrollTo()
            .performClick()

        composeRule.onAllNodesWithText(context.getString(R.string.label_hidden_network)).assertCountEquals(1)
        composeRule.onAllNodesWithText(context.getString(R.string.label_wifi_security)).assertCountEquals(1)
    }

    @Test
    fun failedValidation_focusesTheFirstInvalidField() {
        setScreenContent()
        val context = appContext

        composeRule
            .onNodeWithText(context.getString(R.string.action_sms))
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasSetTextAction(), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .firstOrNull()
                ?.config
                ?.getOrElse(SemanticsProperties.Focused) { false } == true
        }

        composeRule.onAllNodes(hasSetTextAction(), useUnmergedTree = true)[0].assertIsFocused()
    }

    @Test
    fun wifiOptions_openAboveTheActions() {
        setSuppliedScreenContent()

        composeRule
            .onNodeWithText(appContext.getString(R.string.label_advanced_wifi_options))
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText(appContext.getString(R.string.label_hidden_network)).assertIsDisplayed()
        assertAllActionsDisplayed()
    }

    @Test
    fun errorsUnderFieldsTheTemplateDoesNotNeed_areNotShown() {
        // The template of this screen needs neither the account number nor the password.
        val form = CustomerIntakeUiState(accountNumberError = "account error", passwordError = "password error")
        val uiState = mutableStateOf(form)
        setSuppliedScreenContent(uiState = uiState)

        composeRule.onNodeWithText("account error", useUnmergedTree = true).assertDoesNotExist()
        composeRule
            .onNode(editableFieldWithLabel(appContext.getString(R.string.label_wifi_password)))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))

        // A password that was typed goes into the QR code, so its error counts.
        uiState.value = form.copy(password = "short")
        composeRule
            .onNode(editableFieldWithLabel(appContext.getString(R.string.label_wifi_password)))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
    }

    @Test
    fun keyboardNext_followsCustomerThenWifiOrderAndKeepsActionsVisible() {
        val keyboardVisible = AtomicBoolean(false)
        setSuppliedScreenContent(onKeyboardVisibility = { keyboardVisible.set(it) })
        val fieldLabels =
            listOf(
                R.string.label_customer_name,
                R.string.label_customer_phone,
                R.string.label_account_number,
                R.string.label_wifi_ssid,
                R.string.label_wifi_password,
            )
        composeRule
            .onNode(editableFieldWithLabel(appContext.getString(fieldLabels.first())))
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { keyboardVisible.get() }

        fieldLabels.zipWithNext().forEach { (current, next) ->
            composeRule.onNode(editableFieldWithLabel(appContext.getString(current))).performImeAction()
            composeRule.onNode(editableFieldWithLabel(appContext.getString(next))).assertIsFocused()
            assertDisplayed(R.string.action_sms, R.string.action_show_qr)
        }
        // Share and Copy leave their room to the form while the keyboard is open.
        composeRule.onNodeWithText(appContext.getString(R.string.action_copy)).assertDoesNotExist()
    }

    @Test
    fun compactScreenWithDoubleTextSize_keepsPinnedActionsUsable() {
        val smsRequested = AtomicBoolean(false)
        setSuppliedScreenContent(
            fontScale = 2f,
            actions = noOpCustomerIntakeActions().copy(onSmsClick = { smsRequested.set(true) }),
        )

        assertAllActionsDisplayed()
        composeRule.onNodeWithText(appContext.getString(R.string.action_sms)).performClick()

        assertTrue(smsRequested.get())
    }

    @Test
    fun undoBar_leavesWhenTheNextCustomerIsTyped() {
        setScreenContent()
        nameField().performTextInput("Jordan Example")
        tapNewCustomer()
        undoButton().assertIsDisplayed()

        nameField().performTextInput("Casey Sample")

        undoButton().assertDoesNotExist()
        nameField().assert(hasText("Casey Sample", substring = true))
    }

    @Test
    fun undoBar_restoresTheFormAndClosesByItself() {
        setScreenContent()
        nameField().performTextInput("Jordan Example")
        tapNewCustomer()
        undoButton().activate()
        nameField().assert(hasText("Jordan Example", substring = true))

        tapNewCustomer()
        undoButton().assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(UNDO_BAR_LIMIT_MILLIS)

        undoButton().assertDoesNotExist()
    }

    @Test
    fun undoBar_staysWhenAnUnusableTemplateIsChosen() {
        val unusable = Template(id = "unusable-template", name = "Old welcome", content = "No placeholders")
        runBlocking { SettingsStore(appContext).saveTemplate(unusable) }
        setScreenContent()
        nameField().performTextInput("Jordan Example")
        tapNewCustomer()
        undoButton().assertIsDisplayed()

        templateSelectionViewModel.selectTemplate(unusable.id)
        composeRule.waitUntil(timeoutMillis = 5_000L) { soundPlayer.beepCount == 1 }

        undoButton().activate()
        nameField().assert(hasText("Jordan Example", substring = true))
    }

    @Test
    fun undoKey_doesNotBringBackThePreviousCustomer() {
        setScreenContent()
        val password = composeRule.onNode(editableFieldWithLabel(appContext.getString(R.string.label_wifi_password)))
        password.performScrollTo().performClick()
        password.performTextInput("sunny-lake-42")
        // A cursor key makes the field remember the text at once, instead of after five seconds.
        password.performKeyInput { pressKey(Key.MoveHome) }
        password.assert(hasText("sunny-lake-42", substring = true))
        tapNewCustomer()

        // A tap would miss while the keyboard slides out, and Ctrl+Z would then go nowhere.
        password.performSemanticsAction(SemanticsActions.RequestFocus)
        password.assertIsFocused()
        password.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }

        composeRule.runOnIdle { assertEquals("", customerIntakeViewModel.uiState.value.password) }
    }

    @Test
    fun privacyNote_showsAtTheTopWithoutAKeyboard() {
        val ssidField = reachTheLimitWhileTypingTheNetworkName()

        composeRule.waitUntil(timeoutMillis = 5_000) { !keyboardVisible.get() }
        ssidField.assertIsNotFocused()
        composeRule.onNode(hasScrollAction()).assert(isScrolledToTop)
        privacyNote()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun privacyNote_showsAtTheTopWhenTheAppIsUsedByKeys() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.setInTouchMode(false)
        try {
            reachTheLimitWhileTypingTheNetworkName()

            composeRule.onNode(hasScrollAction()).assert(isScrolledToTop)
            privacyNote().assertIsDisplayed()
        } finally {
            instrumentation.setInTouchMode(true)
        }
    }

    /** Ends with an empty form and new text fields, as the ViewModel leaves it. */
    private fun reachTheLimitWhileTypingTheNetworkName(): SemanticsNodeInteraction {
        val uiState = mutableStateOf(CustomerIntakeUiState(ssid = "HomeNet"))
        val formNumber = mutableStateOf(0)
        setSuppliedScreenContent(
            uiState = uiState,
            formNumber = formNumber,
            onKeyboardVisibility = keyboardVisible::set,
        )
        val ssidField = composeRule.onNode(editableFieldWithLabel(appContext.getString(R.string.label_wifi_ssid)))
        ssidField.performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { keyboardVisible.get() }
        composeRule.onNode(hasScrollAction()).assert(!isScrolledToTop)

        composeRule.runOnIdle {
            uiState.value = CustomerIntakeUiState(clearedForPrivacy = true)
            formNumber.value++
        }
        composeRule.waitForIdle()
        return ssidField
    }

    @Test
    fun privacyNote_leavesWithoutMovingTheFieldThatIsTypedIn() {
        val uiState = mutableStateOf(CustomerIntakeUiState(clearedForPrivacy = true))
        val actions =
            noOpCustomerIntakeActions().copy(onSsidChanged = { uiState.value = CustomerIntakeUiState(ssid = it) })
        setSuppliedScreenContent(
            uiState = uiState,
            // The full height, because the keyboard takes its share of it.
            size = Modifier.width(320.dp).fillMaxHeight(),
            fontScale = 2f,
            onKeyboardVisibility = keyboardVisible::set,
            actions = actions,
        )
        val ssidField = composeRule.onNode(editableFieldWithLabel(appContext.getString(R.string.label_wifi_ssid)))
        ssidField.performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { keyboardVisible.get() }
        privacyNote().assertIsNotDisplayed()
        val topBefore = ssidField.getUnclippedBoundsInRoot().top

        ssidField.performTextInput("H")

        privacyNote().assertDoesNotExist()
        assertEquals(topBefore.value, ssidField.getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Test
    fun newCustomer_startsAtTheTopWithTheDefaultView() {
        setScreenContent()
        val hidePassword = appContext.getString(R.string.content_desc_hide_password)
        val showPassword = appContext.getString(R.string.content_desc_show_password)
        nameField().performTextInput("Jordan Example")
        composeRule.onNodeWithContentDescription(hidePassword).activate()
        composeRule.onNodeWithContentDescription(showPassword).assertExists()
        composeRule.onNodeWithText(appContext.getString(R.string.label_advanced_wifi_options)).activate()
        composeRule.onNodeWithText(appContext.getString(R.string.label_hidden_network)).performScrollTo()

        tapNewCustomer()

        nameField().assertIsDisplayed()
        // The name field can still be in view on a tall phone when the form is not at the top.
        composeRule.onNode(hasScrollAction()).assert(isScrolledToTop)
        composeRule.onNodeWithText(appContext.getString(R.string.label_hidden_network)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(hidePassword).assertExists()
    }

    @Test
    fun networkNameEndingInASpace_isPointedOutWhileTyping() {
        assertOuterSpaceIsPointedOut(R.string.label_wifi_ssid, typed = "Cafe ", next = "Guest")
    }

    @Test
    fun passwordEndingInASpace_isPointedOutWhileTyping() {
        assertOuterSpaceIsPointedOut(R.string.label_wifi_password, typed = "password123 ", next = "4")
    }

    private fun assertOuterSpaceIsPointedOut(
        @StringRes label: Int,
        typed: String,
        next: String,
    ) {
        setScreenContent()
        val hint =
            composeRule.onNodeWithText(
                appContext.getString(R.string.intake_outer_space_hint),
                useUnmergedTree = true,
            )
        val field = composeRule.onNode(editableFieldWithLabel(appContext.getString(label)))
        field.performScrollTo().performClick()
        // The keyboard covers the lower half, where the hint has to be scrolled into view.
        composeRule.waitUntil(timeoutMillis = 5_000) { keyboardVisible.get() }

        composeRule.mainClock.autoAdvance = false
        field.performTextInput(typed)
        composeRule.mainClock.advanceTimeBy(BETWEEN_WORDS_MILLIS)
        hint.assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(TYPING_PAUSE_MILLIS)
        hint.assertIsDisplayed()

        composeRule.mainClock.autoAdvance = true
        field.performTextInput(next)
        hint.assertDoesNotExist()
    }

    @Test
    fun settings_button_invokes_callback() {
        setScreenContent()
        val context = appContext

        composeRule
            .onNodeWithContentDescription(context.getString(R.string.content_desc_settings))
            .performClick()

        assertTrue(settingsOpened.get())
    }

    private val isScrolledToTop =
        SemanticsMatcher("is scrolled to the top") { node ->
            node.config[SemanticsProperties.VerticalScrollAxisRange].value() == 0f
        }

    private fun nameField() =
        composeRule.onNode(editableFieldWithLabel(appContext.getString(R.string.label_customer_name)))

    private fun undoButton() = composeRule.onNodeWithText(appContext.getString(R.string.action_undo))

    private fun privacyNote() = composeRule.onNodeWithText(appContext.getString(R.string.intake_privacy_note_title))

    private fun tapNewCustomer() {
        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.content_desc_new_customer))
            .activate()
    }

    /** Clicks without a screen position, which would be wrong while the keyboard slides in or out. */
    private fun SemanticsNodeInteraction.activate() = performSemanticsAction(SemanticsActions.OnClick)

    private fun editableFieldWithLabel(label: String): SemanticsMatcher =
        hasSetTextAction() and hasText(label, substring = true)

    private fun assertAllActionsDisplayed() =
        assertDisplayed(R.string.action_sms, R.string.action_show_qr, R.string.action_share, R.string.action_copy)

    private fun assertDisplayed(
        @StringRes vararg labels: Int,
    ) {
        labels.forEach { label ->
            composeRule.onNodeWithText(appContext.getString(label)).assertIsDisplayed()
        }
    }

    private fun setSuppliedScreenContent(
        uiState: State<CustomerIntakeUiState> = mutableStateOf(CustomerIntakeUiState()),
        formNumber: State<Int> = mutableStateOf(0),
        size: Modifier = Modifier.width(320.dp).height(560.dp),
        fontScale: Float = 1f,
        onKeyboardVisibility: (Boolean) -> Unit = {},
        actions: CustomerIntakeActions = noOpCustomerIntakeActions(),
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                SideEffect { onKeyboardVisibility(keyboardVisible) }
                CyberpunkTheme {
                    Box(modifier = size) {
                        CustomerIntakeScreen(
                            uiState = uiState.value,
                            formNumber = formNumber.value,
                            templateUiState = TemplateSelectionUiState(isLoading = false),
                            snackbarHostState = remember { SnackbarHostState() },
                            formFocusTargets = remember { CustomerFormFocusTargets() },
                            copySuccess = false,
                            actions = actions,
                            onOpenSettings = {},
                        )
                    }
                }
            }
        }
    }

    private fun setScreenContent() {
        composeRule.setContent {
            val isKeyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            SideEffect { keyboardVisible.set(isKeyboardVisible) }
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides customerIntakeViewModel,
                    LocalTemplateSelectionViewModel provides templateSelectionViewModel,
                    LocalNavigator provides navigator,
                    LocalSoundPlayer provides soundPlayer,
                ) {
                    CustomerIntakeRoute(
                        onOpenSettings = { settingsOpened.set(true) },
                        onOpenTemplates = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun noOpCustomerIntakeActions() =
        CustomerIntakeActions(
            onDismissQr = {},
            onClearForm = {},
            onTemplateSelected = {},
            onCustomerNameChanged = {},
            onCustomerPhoneChanged = {},
            onSsidChanged = {},
            onSecurityTypeChanged = { _: WifiQrGenerator.SecurityType -> },
            onHiddenNetworkChanged = {},
            onPasswordChanged = {},
            onPasswordVisibilityToggle = {},
            onAccountNumberChanged = {},
            onPasted = {},
            onFieldLeft = {},
            onSmsClick = {},
            onShareClick = {},
            onCopyClick = {},
            onShowQr = {},
        )
}

private const val UNDO_BAR_LIMIT_MILLIS = 11_000L
private const val BETWEEN_WORDS_MILLIS = 300L
private const val TYPING_PAUSE_MILLIS = 1_000L
