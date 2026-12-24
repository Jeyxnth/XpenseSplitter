package com.example.xpensesplitter.domain

/**
 * Builds the standard `upi://pay` link that every UPI app on Android opens with the payee,
 * amount and note filled in. The payer still checks it and enters their PIN in that app.
 *
 * No merchant fields (mc, tr): this is a payment between two people.
 */
object UpiLink {
    /** UPI apps cut notes off around here; longer notes are trimmed with an ellipsis. */
    const val NOTE_MAX = 50

    fun pay(payeeUpiId: String, payeeName: String, amountPaise: Long, note: String?): String? {
        val vpa = payeeUpiId.trim()
        if (!Validation.isValidUpi(vpa) || amountPaise <= 0) return null
        val params = buildList {
            add("pa" to vpa.lowercase())
            val name = Validation.cleanName(payeeName)
            if (name.isNotEmpty()) add("pn" to name)
            add("am" to amount(amountPaise))
            add("cu" to "INR")
            val tn = note?.let(Validation::cleanName)?.let(::trimNote)
            if (!tn.isNullOrEmpty()) add("tn" to tn)
        }
        return "upi://pay?" + params.joinToString("&") { (k, v) -> "$k=${encode(v)}" }
    }

    /** 361595 -> "3615.95". UPI expects rupees with two decimals and no grouping. */
    fun amount(paise: Long): String = "%d.%02d".format(paise / 100, paise % 100)

    private fun trimNote(note: String): String =
        if (note.length <= NOTE_MAX) note else note.take(NOTE_MAX - 1).trimEnd() + "…"

    /** Percent-encodes everything outside the unreserved set, as UTF-8; spaces become %20, never +. */
    fun encode(value: String): String = buildString {
        value.toByteArray(Charsets.UTF_8).forEach { b ->
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '.' || ch == '_' || ch == '~' || ch == '@') {
                append(ch)
            } else {
                append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 0xF])
            }
        }
    }
}
