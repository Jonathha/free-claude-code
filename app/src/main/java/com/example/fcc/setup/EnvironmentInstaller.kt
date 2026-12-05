package com.example.fcc.setup

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

internal object EnvironmentInstaller {
    private const val PREFS = "fcc_environment_setup"
    private const val VERSION = 1
    private val lock = Mutex()

    fun isReady(context: Context): Boolean {
        val root = context.filesDir
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("version", 0) == VERSION &&
            File(root, "workspace").isDirectory &&
            File(root, "fcc/admin_static/index.html").isFile &&
            File(root, "fcc/LICENSE").isFile
    }

    suspend fun install(context: Context, emit: suspend (SetupState) -> Unit) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val app = context.applicationContext
                val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                check(prefs.edit().remove("version").commit()) { "Não foi possível iniciar o registro da instalação." }
                emit(SetupState(0, 4, "Verificando a compatibilidade do Android"))
                check(Build.SUPPORTED_ABIS.isNotEmpty()) { "Arquitetura do dispositivo não identificada." }
                val root = app.filesDir
                val workspace = File(root, "workspace")
                val assets = File(root, "fcc")
                emit(SetupState(1, 15, "Preparando os diretórios locais"))
                verifySetupDirectory(workspace)
                verifySetupDirectory(assets)
                val entries = listSetupAssets(app.assets, "fcc")
                check(entries.isNotEmpty()) { "Componentes não encontrados no APK." }
                emit(SetupState(2, 25, "Verificando os componentes incluídos no APK", "0 / ${entries.size} arquivos"))
                installSetupAssets(app.assets, assets, entries) { done ->
                    if (done == entries.size || done % 5 == 0) {
                        val progress = 25 + (done * 60 / entries.size)
                        emit(SetupState(2, progress, "Instalando e conferindo os arquivos", "$done / ${entries.size} arquivos"))
                    }
                }
                emit(SetupState(3, 92, "Verificando o terminal e o workspace"))
                val result = verifySetupEnvironment(app, workspace)
                check(prefs.edit().putInt("version", VERSION).commit()) { "Não foi possível salvar a configuração." }
                emit(SetupState(3, 100, result, "Ambiente local", ready = true))
            }
        }
}
