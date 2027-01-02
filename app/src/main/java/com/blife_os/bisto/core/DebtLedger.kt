package com.blife_os.bisto.core

/** Which way a debt runs. */
enum class DebtDirection { OWED_TO_ME, I_OWE }

data class DebtLine(val person: String, val direction: DebtDirection, val amountMinor: Long)

data class DebtSummary(
    val owedToMeMinor: Long,
    val iOweMinor: Long
) {
    /** What is left when the two sides cancel out. Positive means people owe him. */
    val netMinor: Long get() = owedToMeMinor - iOweMinor
}

object DebtLedger {

    fun summary(lines: List<DebtLine>): DebtSummary = DebtSummary(
        owedToMeMinor = lines.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { it.amountMinor },
        iOweMinor = lines.filter { it.direction == DebtDirection.I_OWE }.sumOf { it.amountMinor }
    )

    /** One total per person: what they owe him minus what he owes them. */
    fun perPerson(lines: List<DebtLine>): Map<String, Long> {
        val totals = linkedMapOf<String, Long>()
        for (line in lines) {
            val signed = if (line.direction == DebtDirection.OWED_TO_ME) line.amountMinor else -line.amountMinor
            totals[line.person] = (totals[line.person] ?: 0L) + signed
        }
        return totals
    }

    /** "12.50 EGP" from minor units, so no money is ever held in a Double. */
    fun format(amountMinor: Long, currency: String = "EGP"): String {
        val negative = amountMinor < 0
        val absolute = kotlin.math.abs(amountMinor)
        val whole = absolute / 100
        val cents = absolute % 100
        val body = if (cents == 0L) "$whole" else "$whole.${cents.toString().padStart(2, '0')}"
        return if (negative) "-$body $currency" else "$body $currency"
    }
}
