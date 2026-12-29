package com.example.cloud

import android.app.Application
import android.content.res.AssetManager
import com.example.BuildConfig
import dalvik.system.DexClassLoader
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

object CloudRuntime {
    internal lateinit var root: File
    internal lateinit var app: Application
    internal var loader: ClassLoader? = null
    internal var active: CloudOffer? = null
    private var assets: ZipFile? = null
    var nativeDir: File? = null
        private set
    internal val prefs get() = app.getSharedPreferences("fcc-cloud-v1", 0)
    internal val enabled get() = ::app.isInitialized && BuildConfig.FCC_UPDATE_BASE_URL.isNotBlank()

    internal fun initialize(application: Application) {
        app = application
        root = File(app.noBackupFilesDir, "fcc-cloud")
        if (!enabled || !root.isDirectory) return
        runCatching {
            val source = File(app.applicationInfo.sourceDir)
            if (prefs.getString("source", null) != source.path || prefs.getLong("stamp", 0) != source.lastModified()) {
                prefs.edit().clear().commit()
                root.deleteRecursively()
                return
            }
            if (prefs.getBoolean("removed", false)) {
                root.deleteRecursively()
                return
            }
            val hash = prefs.getString("hash", null) ?: return
            val pending = prefs.getString("pending", null)
            if (pending != null) {
                val revision = prefs.getLong("highest", 0)
                if (prefs.getBoolean("trying", false) || !activate(pending, hash, true)) {
                    prefs.edit().remove("pending").remove("trying").putLong("failed", revision).commit()
                } else return
            }
            val current = prefs.getString("current", null)
            if (current != null && !activate(current, hash, false)) {
                prefs.edit().remove("current").commit()
            }
        }.onFailure { android.util.Log.e("FCC", "Falha ao iniciar Nuvem", it) }
    }

    private fun activate(raw: String, hash: String, trial: Boolean): Boolean = runCatching {
        if (trial) check(prefs.edit().putBoolean("trying", true).commit())
        val offer = CloudOffer(raw.toByteArray(), hash)
        val dir = offer.prepare(root)
        val code = offer.parts.first().file(root)
        check(code.setReadOnly())
        val classes = ProductLoader(code, app, dir)
        classes.loadClass("com.example.MainActivity")
        classes.loadClass("com.example.fcc.service.ProxyServerService")
        assets = ZipFile(offer.parts[1].file(root))
        nativeDir = dir
        active = offer
        loader = classes
        true
    }.getOrDefault(false)

    internal fun confirm() {
        val offer = active ?: return
        if (!prefs.getBoolean("trying", false)) return
        val pending = prefs.getString("pending", null) ?: return
        if (pending != String(offer.bytes, Charsets.UTF_8)) return
        check(prefs.edit().putString("current", pending).remove("pending").remove("trying").commit())
        val keep = offer.parts.map { it.file(root) } + listOfNotNull(nativeDir)
        root.listFiles()?.filterNot { it in keep }?.forEach { it.deleteRecursively() }
    }

    fun open(manager: AssetManager, name: String): InputStream {
        val zip = assets ?: return manager.open(name)
        val entry = zip.getEntry("assets/$name") ?: return manager.open(name)
        return zip.getInputStream(entry)
    }

    fun hasAsset(name: String) = assets?.getEntry("assets/$name") != null
}

// Keep platform, AndroidX, the loader and integrity state in the installed class loader.
private class ProductLoader(code: File, app: Application, native: File) :
    DexClassLoader(code.path, app.codeCacheDir.path, native.path, app.classLoader) {
    override fun loadClass(name: String, resolve: Boolean): Class<*> {
        if (!name.startsWith("com.example.") || name.startsWith("com.example.cloud.") ||
            name.startsWith("com.example.fcc.integrity.") || name.startsWith("com.example.fcc.diagnostics.") ||
            name == "com.example.FccApplication" || name == "com.example.BuildConfig") {
            return super.loadClass(name, resolve)
        }
        return synchronized(this) {
            val type = findLoadedClass(name) ?: findClass(name)
            if (resolve) resolveClass(type)
            type
        }
    }
}
