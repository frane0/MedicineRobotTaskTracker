package com.medicinerobot.tasktracker.ui

import java.util.Locale

/** Web arayüzündeki tr-TR sayı biçimiyle uyumlu görünüm. */
fun fmt(value: Double, digits: Int = 3): String =
    String.format(Locale("tr", "TR"), "%.${digits}f", value)

fun fmtInt(value: Int): String = String.format(Locale("tr", "TR"), "%d", value)
