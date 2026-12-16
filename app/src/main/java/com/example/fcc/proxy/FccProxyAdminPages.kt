package com.example.fcc.proxy

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get

internal fun Route.installFccProxyAdminPages(adminController: AdminApiController, access: FccProxyAccess) {
    // Loopback-only Admin UI & APIs
    get("/admin") { serveFccProxyAdminPage(call, adminController, access) }
    get("/admin/model_config") { serveFccProxyAdminPage(call, adminController, access) }
    get("/admin/messaging") { serveFccProxyAdminPage(call, adminController, access) }
    get("/admin/integrations") { serveFccProxyAdminPage(call, adminController, access) }

    get("/admin/assets/{version}/{file...}") {
        if (!access.requireLoopback(call)) return@get
        val filename = call.parameters.getAll("file")?.joinToString("/").orEmpty()
        val asset = adminController.readAsset(filename)
        if (asset == null) {
            call.respondFccProxyError(HttpStatusCode.NotFound, "Admin asset not found")
        } else {
            call.respondBytes(asset.first, ContentType.parse(asset.second))
        }
    }
}

private suspend fun serveFccProxyAdminPage(call: RoutingCall, adminController: AdminApiController, access: FccProxyAccess) {
    if (!access.requireLoopback(call)) return
    if (com.example.BuildConfig.FCC_EMBEDDED_OC) {
        call.response.header("Cache-Control", "no-store")
        call.response.header("X-Frame-Options", "DENY")
        call.response.header("Referrer-Policy", "no-referrer")
    }
    val html = adminController.renderAdminHtml()
    if (html == null) {
        call.respondFccProxyError(HttpStatusCode.NotFound, "Admin UI assets missing")
    } else {
        call.respondText(html, ContentType.Text.Html, HttpStatusCode.OK)
    }
}
