package com.kai.agent.account

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PendingImage(val id:String,val prompt:String,val wallet:String,val freeOnly:Boolean) {
    fun json()=JSONObject().put("id",id).put("prompt",prompt).put("wallet",wallet).put("freeOnly",freeOnly)
    companion object {fun read(o:JSONObject?)=o?.let {PendingImage(it.getString("id"),it.getString("prompt"),it.getString("wallet"),it.getBoolean("freeOnly"))}}
}
data class GeneratedImage(val id:String,val prompt:String,val base64:String)
class ImageGenerationClient(private val origin:String=CREDIT_ORIGIN,client:OkHttpClient=OkHttpClient()) {
    private val http=client.newBuilder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .connectTimeout(20,TimeUnit.SECONDS).readTimeout(220,TimeUnit.SECONDS).callTimeout(240,TimeUnit.SECONDS).build()
    suspend fun generate(account:CreditAccount,pending:PendingImage):GeneratedImage=suspendCancellableCoroutine { c ->
        require(account.token.isNotBlank() && pending.prompt.isNotBlank() && pending.prompt.length<=4000)
        require(pending.wallet==account.wallet && pending.freeOnly==account.freeOnly) {"Restore the credit account and settings used for this saved image."}
        require(pending.id.matches(Regex("[A-Za-z0-9._:-]{8,128}")))
        val body=JSONObject().put("model","akash-flux2-klein-4b").put("prompt",pending.prompt).put("freeOnly",pending.freeOnly)
        if(pending.wallet.isNotBlank())body.put("creditWallet",pending.wallet)
        val call=http.newCall(Request.Builder().url("$origin/platform/api/images/generations").header("Authorization","Bearer ${account.token}")
            .header("Idempotency-Key",pending.id).post(body.toString().toRequestBody("application/json".toMediaType())).build())
        c.invokeOnCancellation {call.cancel()}
        call.enqueue(object:Callback {
            override fun onFailure(call:Call,e:IOException) {if(c.isActive)c.resumeWithException(AccountFailure(0,"The image connection was interrupted. Recover the saved request to avoid generating another image."))}
            override fun onResponse(call:Call,response:Response) {response.use {r ->
                try {
                    if(!r.isSuccessful)throw AccountFailure(r.code,when(r.code) {
                        401 -> "Your sign-in expired. Sign in again."
                        402 -> "You need more available credits for this image."
                        409,410 -> "This saved image request failed or expired. Clear it to start a new request."
                        429 -> "The image service is busy or your allowance is exhausted. Try again shortly."
                        else -> "Image generation could not finish. Recover the saved request before starting another image."
                    })
                    val source=r.body?.source() ?: error("Empty image response")
                    if(source.request(8L*1024*1024+1))throw AccountFailure(502,"The image response was too large.")
                    val result=JSONObject(source.readUtf8())
                    val b64=result.getJSONArray("data").getJSONObject(0).getString("b64_json")
                    require(result.getString("model")=="akash-flux2-klein-4b" && result.getJSONObject("kai").getString("credits_atoms")=="1750000")
                    require(b64.matches(Regex("iVBORw0KGgo[A-Za-z0-9+/]*={0,2}")))
                    val image=GeneratedImage(result.getString("id"),pending.prompt,b64)
                    if(c.isActive)c.resume(image)
                }catch(e:Exception) {if(c.isActive)c.resumeWithException(if(e is AccountFailure)e else AccountFailure(502,"The image response could not be verified. Recover the saved request."))}
            }}
        })
    }
}
