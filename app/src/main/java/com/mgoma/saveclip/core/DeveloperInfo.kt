package com.mgoma.saveclip.core

/** Developer contact details shown on the About screen. */
object DeveloperInfo {
    const val NAME = "MR-Gomaa"
    const val INITIALS = "MG"
    const val PHONE_DISPLAY = "0128 413 3000"
    private const val PHONE_LOCAL = "01284133000"

    /** International digits for wa.me (Egypt, +20, without the leading 0). */
    fun whatsappDigits(): String = "20" + PHONE_LOCAL.removePrefix("0")

    fun whatsappUrl(): String = "https://wa.me/" + whatsappDigits()

    fun dialUri(): String = "tel:$PHONE_LOCAL"
}
