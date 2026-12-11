package com.jk.expensetracker.sms

import java.math.RoundingMode
import java.security.MessageDigest

/** What could be read from one transaction text. Amounts are in minor units (pesewas). */
data class ParsedSms(
    val type: String,            // "expense" or "income"
    val amountMinor: Long,
    val counterparty: String?,
    val transactionId: String?,
    val reference: String?,      // the free-text "Reference:" the sender typed
    val feeMinor: Long,
)

/**
 * Reads Mobile Money (MTN MoMo, Telecel Cash, AirtelTigo Money) and bank alert texts.
 *
 * Pure Kotlin with no Android classes, so it is covered by plain JVM unit tests
 * (app/src/test/.../SmsParserTest.kt). To support a new message format, add a sample
 * text to the tests first, then adjust the patterns here.
 */
object SmsParser {

    private const val CUR = """(?:GHS|GH₵|GH¢|GHC|₵|¢)"""
    private const val NUM = """([0-9]{1,3}(?:,[0-9]{3})+(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)"""
    private val IC = setOf(RegexOption.IGNORE_CASE)

    private val amountRe = Regex("""$CUR\s?:?\s?$NUM""", IC)
    private val labelledAmountRe = Regex("""\b(?:Amt|Amount)\s*[:=]?\s*(?:$CUR)?\s?$NUM""", IC)

    /** Words just before an amount that mean it is not the transaction amount. */
    private val notMainAmountRe = Regex("""(balance|bal\b|fee|tax|levy|charge|commission|limit|avail)""", IC)

    private val incomeRe = Regex(
        """\b(received|credited|cash\s?in|deposited|deposit\b|refund(?:ed)?|reversal|reversed|you have been paid|transfer from)""",
        IC,
    )
    private val expenseRe = Regex(
        """\b(payment made|payment of|payment for|paid|sent|debited|cash\s?out|withdrawal|withdrawn|withdraw|purchased?|bought|transfer(?:red)? to|transfer of)\b""",
        IC,
    )
    private val crDrRe = Regex("""\b(CR|DR)\b""")

    /** Texts that mention money but are not a completed transaction. */
    private val notATransactionRe = Regex(
        """(failed|unsuccessful|not successful|insufficient|declined|\bOTP\b|one[- ]time (?:password|code)|verification code|""" +
            """has requested|is requesting|request to pay|approve this|will be debited|will be credited|reminder)""",
        IC,
    )

    private val stopWords =
        """(?=\s*(?:\.\s|\.$|,|;|:|\bon\s|\bat\s|\bCurrent\b|\bReference\b|\bRef\b|\bYour\b|\bTrans|\bFinancial\b|\bwith\b|\bvia\b|\bFee\b|\bNew\b|\bBal|\bwas\b|\bhas\b|\bhave\b|\bis\b|\bfor\b|\bfrom\b|$))"""
    private val fromRe = Regex("""\bfrom\s+(.+?)$stopWords""", IC)
    private val toRe = Regex("""\bto\s+(.+?)$stopWords""", IC)
    private val descRe = Regex(
        """\b(?:Desc|Narration|Description|Details)\s*[:\-]\s*([^.\n]{2,40}?)(?=\s*(?:\.|,|;|\bBal|\bAvail|\bRef|\bTrans|\bon\s|$))""",
        IC,
    )

    private val txnIdRe = Regex("""(?:Financial\s+)?Trans(?:action)?\.?\s*(?:ID|No\.?|Number)\s*[:\-]?\s*([A-Za-z0-9]{4,})""", IC)
    private val leadingIdRe = Regex("""^\s*([0-9A-Z]{8,})\s+Confirmed""")
    private val referenceRe = Regex("""\bReference\s*[:\-]\s*([^.\n]{1,40})""", IC)
    private val feeRe = Regex("""\b(?:fee|e-?levy|tax)\w*\s*(?:charged|was|of|is)?\s*[:\-]?\s*$CUR\s?$NUM""", IC)

    private val phonePrefixRe = Regex("""^\+?[0-9][0-9 ]{6,}\s*-?\s*""")

    /** Personal numbers (+233 24 ..., 0241234567) are never trusted: fake "I sent you money" texts come from them. */
    fun looksLikePhoneNumber(sender: String): Boolean {
        val digits = sender.replace(Regex("""[\s\-+()]"""), "")
        return digits.length >= 7 && digits.all { it.isDigit() }
    }

    fun parse(sender: String, rawBody: String): ParsedSms? {
        if (looksLikePhoneNumber(sender)) return null
        val body = rawBody.replace(Regex("""\s+"""), " ").trim()
        if (body.isEmpty() || notATransactionRe.containsMatchIn(body)) return null

        val amountMatch = mainAmount(body) ?: return null
        val amount = toMinor(amountMatch.groupValues[1]) ?: return null
        if (amount <= 0) return null

        val type = direction(body) ?: return null

        val after = body.substring(amountMatch.range.last + 1)
        val counterparty = (if (type == "income") fromRe.find(after) ?: toRe.find(after) else toRe.find(after) ?: fromRe.find(after))
            ?.groupValues?.get(1)
            ?.let(::cleanName)
            ?: descRe.find(body)?.groupValues?.get(1)?.let(::cleanName)

        val txnId = txnIdRe.find(body)?.groupValues?.get(1) ?: leadingIdRe.find(body)?.groupValues?.get(1)
        val reference = referenceRe.find(body)?.groupValues?.get(1)?.trim()
            ?.takeUnless { it.length < 2 || it.matches(Regex("""[\d\-./ ]{0,3}""")) || it.equals("n/a", true) }
        val fee = feeRe.findAll(body).sumOf { toMinor(it.groupValues[1]) ?: 0L }

        return ParsedSms(type, amount, counterparty, txnId, reference, fee)
    }

    /** Stable key for duplicate detection: the same text from the same sender is one transaction. */
    fun key(sender: String, body: String): String {
        val norm = sender.trim().lowercase() + "|" + body.replace(Regex("""\s+"""), " ").trim()
        val bytes = MessageDigest.getInstance("SHA-256").digest(norm.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun mainAmount(body: String): MatchResult? {
        val found = amountRe.findAll(body).firstOrNull { m ->
            val window = body.substring(maxOf(0, m.range.first - 24), m.range.first)
            !notMainAmountRe.containsMatchIn(window)
        }
        return found ?: labelledAmountRe.find(body)
    }

    private fun direction(body: String): String? {
        val inAt = incomeRe.find(body)?.range?.first ?: Int.MAX_VALUE
        val outAt = expenseRe.find(body)?.range?.first ?: Int.MAX_VALUE
        if (inAt != outAt) return if (inAt < outAt) "income" else "expense"
        return when (crDrRe.find(body)?.groupValues?.get(1)) {
            "CR" -> "income"
            "DR" -> "expense"
            else -> null
        }
    }

    private fun toMinor(s: String): Long? =
        s.replace(",", "").toBigDecimalOrNull()
            ?.movePointRight(2)
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()

    private fun cleanName(raw: String): String? {
        var s = raw.trim().trimEnd('.', ',', '-', ' ')
        val withoutPhone = s.replace(phonePrefixRe, "").trim()
        if (withoutPhone.isNotEmpty()) s = withoutPhone
        if (s.length < 2) return null
        if (s.length > 40) s = s.take(40).trim()
        if (s.any { it.isLetter() } && s == s.uppercase()) {
            s = s.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        }
        return s
    }
}
