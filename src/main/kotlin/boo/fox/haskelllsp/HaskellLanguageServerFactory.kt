package boo.fox.haskelllsp

import boo.fox.haskelllsp.settings.HaskellLspSettings
import boo.fox.haskelllsp.util.HaskellToolResolver
import boo.fox.haskelllsp.wsl.WslHaskellLanguageServer
import boo.fox.haskelllsp.wsl.WslSupport
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.util.SystemInfo
import com.intellij.util.EnvironmentUtil
import com.redhat.devtools.lsp4ij.LanguageServerFactory
import com.redhat.devtools.lsp4ij.LanguageServerManager
import com.redhat.devtools.lsp4ij.ServerStatus
import com.redhat.devtools.lsp4ij.client.LanguageClientImpl
import com.redhat.devtools.lsp4ij.server.ProcessStreamConnectionProvider
import com.redhat.devtools.lsp4ij.server.StreamConnectionProvider
import java.io.File
import java.nio.file.Paths

class HaskellLanguageServerFactory : LanguageServerFactory {
    override fun createConnectionProvider(project: Project): StreamConnectionProvider {
        val wslInfo = WslSupport.detectWsl(project.basePath)
        return if (wslInfo != null) {
            WslHaskellLanguageServer(project, wslInfo)
        } else {
            HaskellLanguageServer(project)
        }
    }

    override fun createLanguageClient(project: Project): LanguageClientImpl = HaskellLanguageClient(project)
}

class HaskellLanguageServer(project: Project) : ProcessStreamConnectionProvider() {
    private fun getProjectWorkingDirectory(project: Project): String? {
        project.basePath?.let { path ->
            val dir = File(path)
            if (dir.exists() && dir.isDirectory) {
                return path
            }
        }
        
        project.guessProjectDir()?.let { baseDir ->
            val path = baseDir.path
            val dir = File(path)
            if (dir.exists() && dir.isDirectory) {
                return path
            }
        }
        
        ProjectRootManager.getInstance(project).contentRoots.firstOrNull()?.let { root ->
            val path = root.path
            val dir = File(path)
            if (dir.exists() && dir.isDirectory) {
                return path
            }
        }
        
        return null
    }

    init {
        val settings = HaskellLspSettings.getInstance()
        val configuredPath = settings.hlsPath.takeIf { it.isNotEmpty() }
        val workingDir = getProjectWorkingDirectory(project)
        val hlsPath = HaskellToolResolver.findHls(workingDir, configuredPath)

        if (!hlsPath.isNullOrEmpty()) {
            super.setCommands(listOf(hlsPath, "--lsp"))
            if (workingDir != null) {
                super.setWorkingDirectory(workingDir)
                val direnvEnv = HaskellToolResolver.loadCleanDirenvEnvironment(workingDir)
                if (!direnvEnv.isNullOrEmpty()) {
                    super.setUserEnvironmentVariables(direnvEnv)
                }
            }
        } else {
            val message = if (configuredPath != null) {
                "Configured Haskell Language Server path is invalid or not executable. Please check the path in Settings | Tools | Haskell LSP."
            } else {
                "Haskell Language Server not found. Configure the path in Settings | Tools | Haskell LSP or make sure it is installed properly and available in PATH."
            }
            NotificationGroupManager.getInstance().getNotificationGroup("Haskell LSP").createNotification(
                "Haskell LSP",
                message,
                NotificationType.ERROR
            ).notify(project)
            LanguageServerManager.getInstance(project).stop("haskellLanguageServer")
        }
    }

    companion object {
        val HLS_EXECUTABLE_NAME: String =
            if (SystemInfo.isWindows) "haskell-language-server-wrapper.exe" else "haskell-language-server-wrapper"
    }
}

// enabling the semanticTokens plugin is required for semantic tokens support
class HaskellLanguageClient(project: Project) : LanguageClientImpl(project) {
    override fun createSettings(): Any =
        mapOf("haskell" to mapOf("plugin" to mapOf("semanticTokens" to mapOf("globalOn" to true))))

    override fun handleServerStatusChanged(serverStatus: ServerStatus) {
        if (serverStatus == ServerStatus.started) {
            triggerChangeConfiguration()
        }
    }
}
