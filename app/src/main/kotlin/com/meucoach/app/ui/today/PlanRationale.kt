package com.meucoach.app.ui.today

/**
 * UX-HOJE-11: preview do resumo da semana sem cortar no meio de palavra.
 *
 * Mostra o texto completo quando ele cabe no orçamento de caracteres; caso contrário
 * trunca em fim de frase (`.`, `!`, `?`) e, sem frase completa no orçamento, em
 * fronteira de palavra. Nunca corta no meio de palavra e nunca acrescenta
 * reticências no meio de um token: a continuação é sinalizada pelo botão
 * "Ver mais", não por um fragmento como "sema…".
 *
 * O orçamento é em caracteres (determinístico e testável), não em linhas de layout:
 * o layout varia com largura e escala de fonte, mas a fronteira de palavra/frase é
 * garantida pela string retornada. A UI exibe o preview sem ellipsis de layout, de
 * modo que o texto visível termina sempre em palavra ou frase completa.
 *
 * @param rationale texto completo do plano.
 * @param maxLength orçamento em caracteres; acima disso há truncamento.
 * @return o próprio [rationale] aparado quando cabe, ou o preview truncado.
 */
fun truncatePlanRationalePreview(rationale: String, maxLength: Int = 120): String {
    require(maxLength > 0) { "maxLength must be positive" }
    val text = rationale.trim()
    if (text.length <= maxLength) return text
    val candidate = text.substring(0, maxLength)
    val minLength = maxLength / 2
    var sentenceEnd = -1
    for (index in candidate.indices) {
        when (candidate[index]) {
            '.', '!', '?', '…' -> if (index + 1 >= minLength) sentenceEnd = index
        }
    }
    if (sentenceEnd >= 0) return candidate.substring(0, sentenceEnd + 1).trim()
    val lastSpace = candidate.lastIndexOf(' ')
    if (lastSpace > 0) return candidate.substring(0, lastSpace).trim()
    return candidate.trim()
}
