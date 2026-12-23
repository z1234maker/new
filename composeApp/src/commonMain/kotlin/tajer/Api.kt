package tajer

import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.json.*

data class Session(val token: String, val userId: String)

class Api {
    private val http = HttpClient()

    private suspend fun check(r: HttpResponse): String {
        val body = r.bodyAsText()
        if (!r.status.isSuccess()) error("رفض الخادم الطلب (${r.status.value})")
        return body
    }

    suspend fun signIn(email: String, password: String): Session {
        val r = http.post("${Config.URL}/auth/v1/token?grant_type=password") {
            header("apikey", Config.KEY)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("email", email); put("password", password) }.toString())
        }
        val o = Json.parseToJsonElement(check(r)).jsonObject
        return Session(
            o.getValue("access_token").jsonPrimitive.content,
            o.getValue("user").jsonObject.getValue("id").jsonPrimitive.content,
        )
    }

    private fun HttpRequestBuilder.auth(s: Session) {
        header("apikey", Config.KEY)
        bearerAuth(s.token)
    }

    suspend fun list(s: Session, path: String): List<JsonObject> =
        Json.parseToJsonElement(check(http.get("${Config.URL}/rest/v1/$path") { auth(s) })).jsonArray.map { it.jsonObject }

    suspend fun post(s: Session, path: String, body: JsonObject) {
        check(http.post("${Config.URL}/rest/v1/$path") {
            auth(s)
            header("Prefer", "return=minimal")
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        })
    }
}