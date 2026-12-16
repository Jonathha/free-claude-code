package com.example.fcc.update

import java.io.File
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test

class ReleaseTransportTest {
    private val origin = "https://fcc-releases.example.test".toHttpUrl()
    private val hash = sha256("abcdef".toByteArray())
    private val apk = ReleaseApk(133,"OB55","Título","",origin.resolve("/api/v1/apk/133/$hash")!!,hash,6)
    private fun transport(status: Int, data: String, inspect: (okhttp3.Request) -> Unit = {}): ReleaseTransport {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            inspect(chain.request())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(status).message("test")
                .header("Content-Range","bytes 3-5/6").header("Retry-After","234")
                .header("X-FCC-Transfer","a".repeat(36)).body(Buffer().writeUtf8(data).asResponseBody(contentLength = if (status == 200) 6L else data.length.toLong())).build()
        }.build()
        return ReleaseTransport(origin,client)
    }

    @Test fun interruptedThenResumedChecksCompleteDigest() {
        val file = File.createTempFile("update",".apk")
        try {
            assertThrows(java.io.EOFException::class.java) { transport(200,"abc").download(apk,file) {} }
            assertEquals("abc",file.readText())
            var progress = 0
            transport(206,"def") {
                assertEquals("bytes=3-",it.header("Range"))
                assertEquals("a".repeat(36),it.header("X-FCC-Transfer"))
            }.download(apk,file) { progress = it }
            assertEquals(99,progress)
            assertEquals("abcdef",file.readText())
            file.writeText("bad")
            assertThrows(IllegalArgumentException::class.java) { transport(206,"def").download(apk,file) {} }
        } finally { file.delete(); File(file.path+".ticket").delete() }
    }

    @Test fun serviceOutageDoesNotFallbackOrRetryImmediately() {
        var calls = 0
        val error = assertThrows(ManifestUnavailable::class.java) {
            transport(503, "") { calls++ }.manifest(5)
        }
        assertEquals(234L, error.retrySeconds)
        assertEquals(1, calls)
    }

    @Test fun limitIsReportedWithoutLooping() {
        var calls = 0
        val file = File.createTempFile("update",".apk")
        try {
            val error = assertThrows(DownloadLimit::class.java) {
                transport(429,"") { calls++ }.download(apk,file) {}
            }
            assertEquals(234L,error.seconds)
            assertEquals(1,calls)
        } finally { file.delete() }
    }
}
