package com.kai.agent.account

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ImageGenerationClientTest {
    private val pending=PendingImage("image-test-intent-0001","A friendly robot","",false)
    private val account=CreditAccount(token="synthetic-test-token",id="fixture-account",freeOnly=false,pendingImage=pending)
    @Test fun requestKeepsOriginalIntentAutomaticWalletAndPaidFallback()=runTest {
        val server=MockWebServer();server.start()
        try {
            server.enqueue(MockResponse().setBody("""{"id":"image-1","model":"akash-flux2-klein-4b","data":[{"b64_json":"iVBORw0KGgo="}],"kai":{"credits_atoms":"1750000"}}"""))
            val result=ImageGenerationClient(server.url("").toString().removeSuffix("/")).generate(account,pending)
            val request=server.takeRequest()
            val body=JSONObject(request.body.readUtf8())
            assertEquals("/platform/api/images/generations",request.path);assertEquals(pending.id,request.getHeader("Idempotency-Key"))
            assertEquals("Bearer synthetic-test-token",request.getHeader("Authorization"));assertFalse(body.has("creditWallet"));assertFalse(body.getBoolean("freeOnly"))
            assertEquals(pending.prompt,result.prompt);assertEquals(1,server.requestCount)
        }finally {server.shutdown()}
    }
    @Test fun savedIntentSurvivesProtectedSettingsAndNeverEntersExport() {
        assertEquals(pending,CreditAccount.read(account.json(true)).pendingImage)
        assertEquals(0,account.json(false).length())
    }
    @Test fun changedWalletIsRejectedBeforeAnyNetworkRequest()=runTest {
        val server=MockWebServer();server.start()
        try {
            val error=runCatching {ImageGenerationClient(server.url("").toString().removeSuffix("/")).generate(account.copy(wallet="changed-wallet"),pending)}.exceptionOrNull()
            assertTrue(error is IllegalArgumentException);assertEquals(0,server.requestCount)
        }finally {server.shutdown()}
    }
    @Test fun failedProviderRequestIsNeverAutomaticallyRetried()=runTest {
        val server=MockWebServer();server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(503))
            val error=runCatching {ImageGenerationClient(server.url("").toString().removeSuffix("/")).generate(account,pending)}.exceptionOrNull()
            assertTrue(error is AccountFailure);assertEquals(1,server.requestCount);assertEquals(pending,account.pendingImage)
        }finally {server.shutdown()}
    }
}
