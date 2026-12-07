package com.example.fcc.proxy

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

internal fun Route.installFccProxyAdminApiRoutes(adminController: AdminApiController, access: FccProxyAccess) {
    get("/admin/api/status") {
        if (!access.requireLoopback(call)) return@get
        call.respondFccProxyJson(HttpStatusCode.OK, adminController.getStatusJson())
    }

    get("/admin/api/config") {
        if (!access.requireLoopback(call)) return@get
        call.respondFccProxyJson(HttpStatusCode.OK, adminController.getConfigJson())
    }

    post("/admin/api/config/apply") {
        if (!access.requireLoopback(call)) return@post
        val body = runCatching { WireTranslators.parseObject(call.receiveText()) }.getOrNull()
        if (body == null) {
            call.respondFccProxyError(HttpStatusCode.BadRequest, "Invalid JSON")
            return@post
        }
        call.respondFccProxyJson(HttpStatusCode.OK, adminController.applyConfigJson(body))
    }

    get("/admin/api/models") {
        if (!access.requireLoopback(call)) return@get
        call.respondFccProxyJson(HttpStatusCode.OK, adminController.getModelsJson())
    }

    post("/admin/api/models/refresh") {
        if (!access.requireLoopback(call)) return@post
        call.respondFccProxyJson(HttpStatusCode.OK, adminController.refreshModelsJson())
    }

    post("/admin/api/providers/{providerId}/test") {
        if (!access.requireLoopback(call)) return@post
        val pid = call.parameters["providerId"].orEmpty()
        call.respondFccProxyJson(HttpStatusCode.OK, adminController.testProviderJson(pid))
    }

    get("/admin/api/providers/{providerId}/local-status") {
        if (!access.requireLoopback(call)) return@get
        val pid = call.parameters["providerId"].orEmpty()
        call.respondFccProxyJson(HttpStatusCode.OK, adminController.testProviderJson(pid))
    }
}
