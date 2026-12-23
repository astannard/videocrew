package com.uppergrades.videoprodpro.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PurchaseServerVerifierTest {
    @Test
    fun derivesVerifyUrlNextToGenerateScript() {
        assertEquals(
            "https://europe-west2-example.cloudfunctions.net/verifyPlaySubscription",
            HttpPurchaseServerVerifier.verifyUrlFor("https://europe-west2-example.cloudfunctions.net/generateScript/"),
        )
    }

    @Test
    fun rejectsMissingOrInsecureUrls() {
        assertNull(HttpPurchaseServerVerifier.verifyUrlFor(""))
        assertNull(HttpPurchaseServerVerifier.verifyUrlFor("http://example.com/generateScript"))
        assertNull(HttpPurchaseServerVerifier.verifyUrlFor("https://example.com"))
    }
}
