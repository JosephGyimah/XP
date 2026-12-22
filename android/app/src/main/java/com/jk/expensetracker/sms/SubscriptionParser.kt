package com.jk.expensetracker.sms

import java.math.RoundingMode

/** What a network or content-service text says about an airtime subscription. */
data class ParsedSubscription(
    /** [SubscriptionParser.WELCOME], [SubscriptionParser.CHARGE] or [SubscriptionParser.CANCELLED]. */
    val kind: String,
    /** Service name as written in the text, e.g. "Games24Pro". */
    val service: String,
    /** Price in minor units (pesewas), if the text gives one. */
    val priceMinor: Long?,
    /** "daily", "weekly", "monthly" or null. */
    val period: String?,
    /** How the text itself says to cancel, if it does. */
    val cancelSmsTo: String?,
    val cancelSmsText: String?,
    val cancelUssd: String?,
)

/**
 * Spots airtime (value-added service) subscription texts: trivia, caller tunes, horoscopes,
 * games and similar services that take airtime every day or week.
 *
 * Pure Kotlin with no Android classes, covered by SubscriptionParserTest. The wording differs by
 * network and service, so to support a new text add it to the tests first, then adjust the patterns.
 */
object SubscriptionParser {
    const val WELCOME = "welcome"
    const val CHARGE = "charge"
    const val CANCELLED = "cancelled"

    private val IC = setOf(RegexOption.IGNORE_CASE)
    private const val CUR = """(?:GHS|GH₵|GH¢|GHC|Ghc|₵|¢)"""
    private const val NUM = """([0-9]+(?:\.[0-9]{1,2})?)"""

    /** Must appear somewhere for a text to count as a subscription text at all. */
    private val subscriptionWordRe = Regex("""subscri|renew|auto-?renew|opt(?:ed)? (?:in|out)|\bvas\b|content service""", IC)

    private val cancelledRe = Regex(
        """unsubscribed|unsubscription (?:was |is )?successful|(?:subscription|service) (?:to [^.]{1,40} )?(?:has been |is |was )?(?:cancelled|canceled|deactivated|stopped|terminated)|""" +
            """(?:cancelled|canceled|deactivated|stopped|ended) your (?:subscription|service)|opted out|no longer subscribed""",
        IC,
    )
    private val chargeRe = Regex(
        """renewed|renewal (?:was |is )?successful|has been charged|you (?:have been|were) charged|been deducted|was deducted|is deducted|has been billed|you were billed|charged (?:you )?$CUR""",
        IC,
    )
    private val welcomeRe = Regex(
        """(?:have |has )?(?:successfully )?subscribed|subscription (?:to [^.]{1,40} )?(?:is |was |has been )?(?:successful|active|activated|confirmed)|welcome to|you have joined|you are now (?:subscribed|registered)""",
        IC,
    )

    /** Texts that use the same words but are about bundles, Mobile Money or codes, not a content service. */
    private val notThisRe = Regex(
        """\bbundles?\b|\b[0-9.]+\s?(?:MB|GB)\b|\bdata\b|\bminutes\b|\bmins\b|mobile money|\bmomo\b|cash ?out|cash ?in|transaction id|""" +
            """financial transaction|\bOTP\b|verification code|one[- ]time (?:password|code)|failed|unsuccessful|insufficient|""" +
            """\bloan\b|qwikloan|xpresso|\bsafe ?box\b|""" +
            // Paid by Mobile Money or card, so the transaction reader already handles them.
            """dstv|gotv|startimes|showmax|netflix|spotify|apple|google play|youtube""",
        IC,
    )

    private val stop = """(?=\s*(?:\.\s|\.$|,|;|:|!|\(|\bat\b|\bfor\b|\bon\b|\bwith\b|\bservice\b|\bhas\b|\bhave\b|\bis\b|\bwas\b|\bwill\b|\bcosts?\b|\bto\s+(?:un|stop|cancel|opt)|$))"""
    private val nameRes = listOf(
        Regex("""\bsubscribed (?:to|for) (?:the )?(.{2,40}?)$stop""", IC),
        Regex("""\bsubscription (?:to|for) (?:the )?(.{2,40}?)$stop""", IC),
        Regex("""\bunsubscribed from (?:the )?(.{2,40}?)$stop""", IC),
        Regex("""\bwelcome to (?:the )?(.{2,40}?)$stop""", IC),
        Regex("""\bfor (?:the )?([A-Za-z0-9&'+-]+(?: [A-Za-z0-9&'+-]+){0,2}) (?:subscription|service)\b""", IC),
        Regex("""\b(?:your|the) ([A-Za-z0-9&'+-]+(?: [A-Za-z0-9&'+-]+){0,2}) (?:subscription|service)\b""", IC),
    )
    private val genericNames = setOf("your", "the", "our", "this", "a", "an", "daily", "weekly", "monthly", "content", "vas", "value added")

    private val priceRe = Regex("""$CUR\s?:?\s?$NUM""", IC)
    private val pesewasRe = Regex("""\b([0-9]{1,3})\s?(?:p|gp|pesewas)\b(?=\s*(?:/|per|a\b|each|daily|weekly|monthly|\.|,|$))""", IC)
    private val dailyRe = Regex("""daily|per day|/\s?day|a day\b|each day|every day|\b1 day\b|24\s?hrs|24 hours""", IC)
    private val weeklyRe = Regex("""weekly|per week|/\s?week|a week\b|each week|every week|7 days""", IC)
    private val monthlyRe = Regex("""monthly|per month|/\s?month|a month\b|each month|every month|30 days""", IC)

    private val smsCancelRe = Regex(
        """\b(?:send|sms|text|reply)\s+["'“]?(STOP|CANCEL|UNSUB(?:SCRIBE)?|OFF|OUT|END|QUIT|NO)(?:\s+([A-Za-z0-9]{1,15}))?["'”]?\s+to\s+([0-9]{3,6})\b""",
        IC,
    )
    private val replyCancelRe = Regex("""\breply\s+["'“]?(STOP|CANCEL|UNSUB(?:SCRIBE)?|OFF)["'”]?\b""", IC)
    private val ussdRe = Regex("""(\*[0-9]{2,5}(?:\*[0-9]{1,4})*#)""")
    private val ussdCancelContextRe = Regex("""(?:unsubscribe|cancel|stop|opt[- ]?out|deactivate|manage)[^.]{0,40}$""", IC)

    fun parse(sender: String, rawBody: String): ParsedSubscription? {
        if (SmsParser.looksLikePhoneNumber(sender)) return null
        val body = rawBody.replace(Regex("""\s+"""), " ").trim()
        if (body.isEmpty() || !subscriptionWordRe.containsMatchIn(body) && !chargeRe.containsMatchIn(body)) return null
        if (notThisRe.containsMatchIn(body)) return null

        val kind = when {
            cancelledRe.containsMatchIn(body) -> CANCELLED
            chargeRe.containsMatchIn(body) -> CHARGE
            welcomeRe.containsMatchIn(body) -> WELCOME
            else -> return null
        }
        // A charge text must mention a subscription or service, or "renewed", to be ours.
        if (kind == CHARGE && !subscriptionWordRe.containsMatchIn(body) && !Regex("""\bservice\b""", IC).containsMatchIn(body)) return null

        val service = serviceName(body) ?: cleanSender(sender) ?: return null

        val price = priceRe.find(body)?.groupValues?.get(1)?.let(::toMinor)
            ?: pesewasRe.find(body)?.groupValues?.get(1)?.toLongOrNull()
        val period = when {
            dailyRe.containsMatchIn(body) -> "daily"
            weeklyRe.containsMatchIn(body) -> "weekly"
            monthlyRe.containsMatchIn(body) -> "monthly"
            else -> null
        }

        var smsTo: String? = null
        var smsText: String? = null
        smsCancelRe.find(body)?.let { m ->
            smsText = listOf(m.groupValues[1].uppercase(), m.groupValues[2]).filter { it.isNotBlank() }.joinToString(" ")
            smsTo = m.groupValues[3]
        }
        if (smsTo == null) {
            replyCancelRe.find(body)?.let { m ->
                val shortcode = sender.trim().takeIf { it.length in 3..6 && it.all(Char::isDigit) }
                if (shortcode != null) { smsTo = shortcode; smsText = m.groupValues[1].uppercase() }
            }
        }
        val ussd = ussdRe.findAll(body).firstOrNull { m ->
            ussdCancelContextRe.containsMatchIn(body.substring(maxOf(0, m.range.first - 45), m.range.first)) ||
                m.value.contains("*0#")
        }?.value

        return ParsedSubscription(kind, service, price?.takeIf { it > 0 }, period, smsTo, smsText, ussd)
    }

    /** Lower-case key so "Games24Pro" and "GAMES24PRO" are the same service. */
    fun key(service: String): String = service.lowercase().replace(Regex("""[^a-z0-9]+"""), "")

    /** Rough cost per month in minor units, used for totals. */
    fun monthlyMinor(priceMinor: Long, period: String?): Long = when (period) {
        "daily" -> priceMinor * 30
        "weekly" -> priceMinor * 52 / 12
        else -> priceMinor
    }

    private fun serviceName(body: String): String? {
        for (re in nameRes) {
            val raw = re.find(body)?.groupValues?.get(1) ?: continue
            val name = tidy(raw) ?: continue
            if (name.lowercase() !in genericNames) return name
        }
        return null
    }

    private fun cleanSender(sender: String): String? {
        val s = sender.trim()
        if (s.isEmpty() || s.equals("MTN", true) || s.equals("Telecel", true) || s.equals("AirtelTigo", true)) return null
        return tidy(s)
    }

    private fun tidy(raw: String): String? {
        var s = raw.trim().trim('"', '\'', '“', '”').trimEnd('.', ',', '-', ' ', '!')
        s = s.replace(Regex("""\s+(?:service|subscription)$""", IC), "")
        if (s.length < 2 || s.none { it.isLetter() }) return null
        if (s.length > 30) s = s.take(30).trim()
        if (s == s.uppercase() && s.length > 4) {
            s = s.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        }
        return s
    }

    private fun toMinor(s: String): Long? =
        s.toBigDecimalOrNull()?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP)?.toLong()
}
