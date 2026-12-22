package com.jk.expensetracker.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Sample texts are written in the style networks and content services use. When a real text
 * is read wrongly, add it here (with personal details removed) and adjust SubscriptionParser.
 */
class SubscriptionParserTest {

    private fun p(sender: String, body: String) = SubscriptionParser.parse(sender, body)

    @Test fun welcomeWithPriceAndCancelCodes() {
        val r = p("2127", "You have successfully subscribed to Guessing Game at GHS 0.40/day. To unsubscribe send CANCEL to 2127 or dial *2127*0#.")!!
        assertEquals(SubscriptionParser.WELCOME, r.kind)
        assertEquals("Guessing Game", r.service)
        assertEquals(40L, r.priceMinor)
        assertEquals("daily", r.period)
        assertEquals("2127", r.cancelSmsTo)
        assertEquals("CANCEL", r.cancelSmsText)
        assertEquals("*2127*0#", r.cancelUssd)
    }

    @Test fun renewalCharge() {
        val r = p("MScorer", "Your MScorer subscription has been renewed. You have been charged GHS 0.75. Send STOP to 4040 to unsubscribe.")!!
        assertEquals(SubscriptionParser.CHARGE, r.kind)
        assertEquals("MScorer", r.service)
        assertEquals(75L, r.priceMinor)
        assertEquals("4040", r.cancelSmsTo)
        assertEquals("STOP", r.cancelSmsText)
    }

    @Test fun deductionForAService() {
        val r = p("CallerTunez", "GHS 0.85 has been deducted from your airtime for Caller Tunez service.")!!
        assertEquals(SubscriptionParser.CHARGE, r.kind)
        assertEquals("Caller Tunez", r.service)
        assertEquals(85L, r.priceMinor)
    }

    @Test fun cancelled() {
        val r = p("MTN", "You have successfully unsubscribed from Daily Horoscope. You will no longer be charged.")!!
        assertEquals(SubscriptionParser.CANCELLED, r.kind)
        assertEquals("Daily Horoscope", r.service)
    }

    @Test fun welcomeInPesewasWithReplyStop() {
        val r = p("1555", "Welcome to Telecel Trivia! You will be charged 85p daily. Reply STOP to opt out.")!!
        assertEquals(SubscriptionParser.WELCOME, r.kind)
        assertEquals("Telecel Trivia", r.service)
        assertEquals(85L, r.priceMinor)
        assertEquals("daily", r.period)
        assertEquals("1555", r.cancelSmsTo)
        assertEquals("STOP", r.cancelSmsText)
    }

    @Test fun weeklyService() {
        val r = p("JobsDotGO", "Your subscription to JobsDotGO Plus is successful. Service costs GHS 1.50 per week. To cancel dial *100#.")!!
        assertEquals(SubscriptionParser.WELCOME, r.kind)
        assertEquals("JobsDotGO Plus", r.service)
        assertEquals(150L, r.priceMinor)
        assertEquals("weekly", r.period)
        assertEquals("*100#", r.cancelUssd)
    }

    @Test fun sameServiceSameKey() {
        assertEquals(SubscriptionParser.key("Games24Pro"), SubscriptionParser.key("GAMES 24 PRO"))
    }

    @Test fun monthlyCost() {
        assertEquals(2550L, SubscriptionParser.monthlyMinor(85, "daily"))
        assertEquals(650L, SubscriptionParser.monthlyMinor(150, "weekly"))
        assertEquals(500L, SubscriptionParser.monthlyMinor(500, "monthly"))
    }

    @Test fun ignoresDataBundles() {
        assertNull(p("MTN", "You have successfully subscribed to Kokrokoo 400MB bundle. Expires in 1 day."))
        assertNull(p("Telecel", "Your daily data subscription has been renewed. You have 1GB valid for 24hrs."))
    }

    @Test fun ignoresMobileMoney() {
        assertNull(p("MobileMoney", "Payment made for GHS 20.00 to KOFI MENSAH. Current Balance: GHS 100.00. Transaction ID: 41234567890."))
    }

    @Test fun ignoresPersonalNumbers() {
        assertNull(p("+233241234567", "You have successfully subscribed to Lucky Draw at GHS 0.50 daily."))
    }

    @Test fun ignoresOrdinaryTexts() {
        assertNull(p("MTN", "Dear customer, recharge today and enjoy bonus airtime."))
    }
}
