package com.basicphone.launcher

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Every page of the device-owner wizard. ./gradlew recordPaparazziDebug */
class OwnerScreensTest {
    @Before fun still() { Motion.entry = false }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, theme = "Theme.Darkbox")

    private fun owner(stage: OwnerSetup.Stage, shell: FakeShell = FakeShell().apply { installed = true; running = true; allowed = true },
                      blockers: List<OwnerSetup.Blocker>? = emptyList(), busy: Boolean = false, error: String? = null) =
        OwnerScreens.page(paparazzi.context, OwnerActivity.page(paparazzi.context, stage, shell, blockers, false, false, busy, error), {}, {})

    @Test fun ownerIntro() = paparazzi.snapshot(owner(OwnerSetup.Stage.INTRO))
    @Test fun ownerGet() = paparazzi.snapshot(owner(OwnerSetup.Stage.GET, FakeShell()))
    @Test fun ownerStart() = paparazzi.snapshot(owner(OwnerSetup.Stage.START))
    @Test fun ownerAllow() = paparazzi.snapshot(owner(OwnerSetup.Stage.ALLOW))
    @Test fun ownerAccounts() = paparazzi.snapshot(owner(OwnerSetup.Stage.ACCOUNTS, blockers = listOf(
        OwnerSetup.Blocker("Google", "me@gmail.com", false), OwnerSetup.Blocker("WhatsApp", "+91 98765 43210", false),
        OwnerSetup.Blocker("Work profile", "Extra user or profile. Remove it for now in Settings.", true))))
    @Test fun ownerActivateError() = paparazzi.snapshot(owner(OwnerSetup.Stage.ACTIVATE,
        error = "Your phone blocks this by default. In Developer options, turn on “USB debugging (Security settings)”, then try again."))
    @Test fun ownerDone() = paparazzi.snapshot(owner(OwnerSetup.Stage.DONE))
}
