package com.aulasandroid.mobiledialoga.core.validation

object PhoneValidator {

    const val TAMANHO_MAXIMO = 11

    // Mantém só os dígitos (DDD + número), no máximo 11
    fun limpar(celular: String): String = celular.filter { it.isDigit() }.take(TAMANHO_MAXIMO)

    private val dddsValidos = setOf(
        11, 12, 13, 14, 15, 16, 17, 18, 19,
        21, 22, 24, 27, 28,
        31, 32, 33, 34, 35, 37, 38,
        41, 42, 43, 44, 45, 46, 47, 48, 49,
        51, 53, 54, 55,
        61, 62, 63, 64, 65, 66, 67, 68, 69,
        71, 73, 74, 75, 77, 79,
        81, 82, 83, 84, 85, 86, 87, 88, 89,
        91, 92, 93, 94, 95, 96, 97, 98, 99
    )

    fun validar(celular: String): String? = when {
        celular.isEmpty() -> "Informe seu celular"
        celular.length != TAMANHO_MAXIMO ||
            celular.any { it !in '0'..'9' } ||
            celular.take(2).toIntOrNull() !in dddsValidos ||
            celular[2] != '9' ||
            celular.drop(2).all { it == '9' } -> "Informe um celular válido com DDD."
        else -> null
    }
}
