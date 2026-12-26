package com.kingpaging.qwelcome.testutil

/** A template text as the app shows it for reading: details have the names of their buttons. */
fun String.asShown(): String = replace("{{ customer_name }}", "Customer name").replace("{{ ssid }}", "Network name")
