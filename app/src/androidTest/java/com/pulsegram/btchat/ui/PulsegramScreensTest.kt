package com.pulsegram.btchat.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pulsegram.btchat.MainActivity
import org.junit.Rule
import org.junit.Test

class PulsegramScreensTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomNavigationSwitchesBetweenThreeTabs() {
        composeRule.onNodeWithText("Чати").assertIsDisplayed()
        composeRule.onNodeWithText("Радар").performClick()
        composeRule.onNodeWithText("Радар").assertIsDisplayed()
        composeRule.onNodeWithText("Налаштування").performClick()
        composeRule.onNodeWithText("Ваш позивний", substring = true).assertIsDisplayed()
    }

    @Test
    fun settingsTabDisplaysProfileAndPanicWipe() {
        composeRule.onNodeWithText("Налаштування").performClick()
        composeRule.onNodeWithText("Змінити ім'я").assertIsDisplayed()
        composeRule.onNodeWithText("Швидке очищення (Panic Wipe)", substring = true).assertIsDisplayed()
    }
}
