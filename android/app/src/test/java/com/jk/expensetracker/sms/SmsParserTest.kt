package com.jk.expensetracker.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsParserTest {

    private fun p(sender: String, body: String) = SmsParser.parse(sender, body)

    @Test fun mtnPaymentReceived() {
        val r = p("MobileMoney", "Payment received for GHS 50.00 from JOHN DOE Current Balance: GHS 120.00 . Available Balance: GHS 120.00. Reference: rent. Transaction ID: 1234567890. TRANSACTION FEE: 0.00")!!
        assertEquals("income", r.type)
        assertEquals(5000L, r.amountMinor)
        assertEquals("John Doe", r.counterparty)
        assertEquals("1234567890", r.transactionId)
        assertEquals("rent", r.reference)
    }

    @Test fun mtnPaymentMadeWithFees() {
        val r = p("MobileMoney", "Payment made for GHS 20.00 to KOFI MENSAH. Current Balance: GHS 100.00. Available Balance: GHS 100.00. Reference: lunch. Transaction ID: 41234567890. Fee was GHS 0.00 Tax charged: GHS 0.20.")!!
        assertEquals("expense", r.type)
        assertEquals(2000L, r.amountMinor)
        assertEquals("Kofi Mensah", r.counterparty)
        assertEquals(20L, r.feeMinor)
    }

    @Test fun mtnMerchantPaymentWithThousands() {
        val r = p("MobileMoney", "Your payment of GHS 1,250.00 to SHOPRITE ACCRA MALL has been completed at 2026-12-11 10:00:00. Reference: 1. Your new balance: GHS 80.00. Fee was GHS 0.00. Financial Transaction Id: 5566778899.")!!
        assertEquals("expense", r.type)
        assertEquals(125000L, r.amountMinor)
        assertEquals("Shoprite Accra Mall", r.counterparty)
        assertNull(r.reference)
        assertEquals("5566778899", r.transactionId)
    }

    @Test fun mtnCashInAndOut() {
        assertEquals("income", p("MobileMoney", "Cash In received for GHS 100.00 from AGENT KWAME. Current Balance: GHS 300.00.")!!.type)
        val out = p("MobileMoney", "Cash Out made for GHS 50.00 to AGENT AMA. Current Balance GHS 250.00. Fee charged: GHS 0.50.")!!
        assertEquals("expense", out.type)
        assertEquals(5000L, out.amountMinor)
        assertEquals(50L, out.feeMinor)
    }

    @Test fun telecelCash() {
        val inc = p("T-CASH", "000123456789 Confirmed. You have received GHS50.00 from 0201234567 - JOHN DOE on 11-Dec-2026 at 10:00. Your Telecel Cash balance is GHS150.00.")!!
        assertEquals("income", inc.type)
        assertEquals("John Doe", inc.counterparty)
        assertEquals("000123456789", inc.transactionId)
        val out = p("T-CASH", "000123456790 Confirmed. GHS20.00 sent to 0241234567 - KOFI MENSAH on 11-Dec-2026 at 10:05. Your Telecel Cash balance is GHS130.00.")!!
        assertEquals("expense", out.type)
        assertEquals("Kofi Mensah", out.counterparty)
    }

    @Test fun airtelTigoMoney() {
        val r = p("AT Money", "You have received GHS 10.00 from 0270000000 ESI BOATENG. Trans ID: 22334455. Your new balance is GHS 40.00.")!!
        assertEquals("income", r.type)
        assertEquals("Esi Boateng", r.counterparty)
    }

    @Test fun bankAlerts() {
        val debit = p("GCB", "Your account 1234XXXX5678 has been debited with GHS 200.00 on 11-DEC-26. Desc: POS PURCHASE SHOPRITE. Bal: GHS 1,000.00")!!
        assertEquals("expense", debit.type)
        assertEquals(20000L, debit.amountMinor)
        assertEquals("Pos Purchase Shoprite", debit.counterparty)

        val dr = p("Ecobank", "Acct: *5678 Amt: GHS100.00 DR Desc: ATM WDL LEGON Bal: GHS900.00")!!
        assertEquals("expense", dr.type)
        assertEquals("Atm Wdl Legon", dr.counterparty)

        val credit = p("Stanbic", "Acct *5678 credited with GHS 500.00 on 11/12/2026. Narration: TRANSFER FROM AMA. Avail Bal: GHS 1,400.00")!!
        assertEquals("income", credit.type)
        assertEquals(50000L, credit.amountMinor)
    }

    @Test fun ignoresNonTransactions() {
        assertNull("personal number", p("+233241234567", "I have sent you GHS 500.00 by mistake please send it back"))
        assertNull("otp", p("MobileMoney", "Your OTP is 123456. Do not share."))
        assertNull("request", p("MobileMoney", "JOHN DOE has requested GHS 20.00 from you. Dial *170# to approve this."))
        assertNull("promo", p("MTN", "Get 5GB for GHS 10. Dial *138#"))
        assertNull("failed", p("MobileMoney", "Transfer of GHS 1,000.00 failed due to insufficient balance."))
    }

    @Test fun keyIsStableAndSenderSpecific() {
        val a = SmsParser.key("MobileMoney", "Payment  made for GHS 1.00")
        assertEquals(a, SmsParser.key("mobilemoney", "Payment made for GHS 1.00 "))
        assertNotEquals(a, SmsParser.key("T-CASH", "Payment made for GHS 1.00"))
    }
}
