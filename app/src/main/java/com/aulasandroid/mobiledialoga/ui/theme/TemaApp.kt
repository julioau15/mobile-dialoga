package com.aulasandroid.mobiledialoga.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Tema do app (claro ou escuro).
 * - A escolha da pessoa fica salva no aparelho (SharedPreferences "dialoga_tema").
 * - Na primeira vez, segue o tema do sistema.
 * - "escuro" é um estado do Compose: ao mudar, todas as telas que usam as cores do tema se redesenham.
 */
object TemaApp {
    private const val ARQUIVO = "dialoga_tema"
    private const val CHAVE = "modo" // "dark" | "light"

    private var preferencias: SharedPreferences? = null

    var escuro by mutableStateOf(false)
        private set

    /** Chamar uma vez, na MainActivity, antes de montar as telas. */
    fun iniciar(contexto: Context) {
        val app = contexto.applicationContext
        val prefs = app.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
        preferencias = prefs
        val sistemaEscuro =
            (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        escuro = when (prefs.getString(CHAVE, null)) {
            "dark" -> true
            "light" -> false
            else -> sistemaEscuro
        }
    }

    fun definir(valor: Boolean) {
        escuro = valor
        preferencias?.edit()?.putString(CHAVE, if (valor) "dark" else "light")?.apply()
    }

    fun alternar() = definir(!escuro)
}
