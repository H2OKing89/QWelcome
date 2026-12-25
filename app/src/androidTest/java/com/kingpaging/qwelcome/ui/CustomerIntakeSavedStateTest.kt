package com.kingpaging.qwelcome.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.di.AppContainer
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.factory.AppViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val PREVIOUS_CUSTOMER = "Jordan Example"

/** What Android keeps of a customer and hands to the form. Only the real saved state shows it. */
@RunWith(AndroidJUnit4::class)
class CustomerIntakeSavedStateTest {
    @Test
    fun newCustomerAfterARotation_leavesNothingOfThePreviousOne() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.intakeViewModel().onCustomerNameChanged(PREVIOUS_CUSTOMER) }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(PREVIOUS_CUSTOMER in activity.stateKeptByAndroid())

                activity.intakeViewModel().clearFormWithUndo()

                assertFalse(PREVIOUS_CUSTOMER in activity.stateKeptByAndroid())
            }
        }
    }

    @Test
    fun anotherAppCannotFillTheForm() {
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), ComponentActivity::class.java)
                .putExtra("intakeName", PREVIOUS_CUSTOMER)
                // The wrong type, which used to stop the app from starting.
                .putExtra("intakePhone", 1)
        ActivityScenario.launch<ComponentActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(CustomerIntakeUiState(), activity.intakeViewModel().uiState.value)
            }
        }
    }

    private fun ComponentActivity.intakeViewModel() =
        ViewModelProvider(this, AppViewModelProvider(AppContainer(this)))[CustomerIntakeViewModel::class.java]

    private fun ComponentActivity.stateKeptByAndroid(): String {
        val state = Bundle()
        InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(this, state)
        return state.toString()
    }
}
