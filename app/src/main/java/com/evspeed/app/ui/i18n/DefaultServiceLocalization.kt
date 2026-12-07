package com.evspeed.app.ui.i18n

import com.evspeed.app.data.AppLanguage

object DefaultServiceLocalization {

    private data class BiText(val id: String, val en: String)

    private val defaultNames = listOf(
        BiText("Kampas Rem Depan", "Front Brake Pads"),
        BiText("Kampas Rem Belakang", "Rear Brake Pads"),
        BiText("Minyak Rem", "Brake Fluid"),
        BiText("Ban & Tekanan Angin", "Tires & Pressure"),
        BiText("Bearing Roda & Komstir", "Wheel & Steering Bearings"),
        BiText("Sokbreker & Kaki-kaki", "Suspension & Chassis"),
        BiText("V-Belt / Rantai (Mid-Drive)", "V-Belt / Chain (Mid-Drive)"),
        BiText("Cek Kelistrikan & Controller", "Electrical & Controller Check")
    )

    private val defaultNotes = listOf(
        BiText("Cek ketebalan kampas dan cakram", "Inspect pad thickness and rotor"),
        BiText("Cek ketebalan kampas / tromol", "Inspect pad or drum shoe wear"),
        BiText("Kuras DOT 3 / DOT 4 secara berkala", "Flush DOT 3 / DOT 4 periodically"),
        BiText("Cek tekanan PSI dan keausan tapak", "Check PSI and tread wear"),
        BiText("Periksa getaran atau bunyi di roda", "Check wheel play or noise"),
        BiText("Cek kebocoran seal dan redaman", "Inspect fork seals and damping"),
        BiText("Lewati atau hapus jika pakai hub motor", "Remove if using a hub motor"),
        BiText("Cek konektor baterai, MCB, dan firmware", "Inspect battery connectors, MCB, and firmware")
    )

    fun localizeName(rawName: String, language: AppLanguage): String {
        val trimmed = rawName.trim()
        val match = defaultNames.firstOrNull {
            it.id.equals(trimmed, ignoreCase = true) || it.en.equals(trimmed, ignoreCase = true)
        } ?: return rawName
        return if (language == AppLanguage.EN) match.en else match.id
    }

    fun localizeNotes(rawNotes: String, language: AppLanguage): String {
        val trimmed = rawNotes.trim()
        val match = defaultNotes.firstOrNull {
            it.id.equals(trimmed, ignoreCase = true) || it.en.equals(trimmed, ignoreCase = true)
        } ?: return rawNotes
        return if (language == AppLanguage.EN) match.en else match.id
    }
}
