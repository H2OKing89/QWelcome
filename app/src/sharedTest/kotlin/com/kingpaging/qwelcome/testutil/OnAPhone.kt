package com.kingpaging.qwelcome.testutil

import android.os.Build
import org.junit.Assume.assumeFalse

/**
 * Skips a test on the computer, where Android is only imitated: no keyboard opens, no font is measured
 * and no screen reader can be switched on.
 */
fun onlyOnAPhone(why: String) = assumeFalse(why, Build.FINGERPRINT == "robolectric")
