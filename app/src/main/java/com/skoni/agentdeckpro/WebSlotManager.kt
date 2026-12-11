package com.skoni.agentdeckpro

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.webkit.ProfileStore
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.Executor

class WebSlotManager {
    private val cache = LinkedHashMap<String, WebView>(4, 0.75f, true)
    private val pendingDownloads = mutableMapOf<String, PendingDownload>()
    private val activeDownloads = mutableMapOf<String, ActiveDownload>()
    private val mainHandler = Handler(Looper.getMainLooper())

    val isMultiProfileSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    val isProxyOverrideSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreate(
        context: Context,
        slot: AccountSlot,
        onStatus: (String) -> Unit
    ): WebView {
        cache[slot.id]?.let { existing ->
            (existing.parent as? android.view.ViewGroup)?.removeView(existing)
            if (existing.url.isNullOrBlank() || existing.url == "about:blank") {
                existing.loadUrl(slot.url)
            }
            return existing
        }

        evictOldestIfNeeded()
        val appContext = context.applicationContext
        val webView = WebView(context)
        configureProfile(webView, slot.id)
        webView.layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }
        webView.addJavascriptInterface(DownloadBridge(appContext), "AgentDeckDownloadBridge")
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "http" || scheme == "https") return false
                if ((scheme == "blob" || scheme == "data") && view != null) {
                    startBlobOrDataDownload(view, appContext, uri.toString(), "", "")
                    return true
                }
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                }.onFailure {
                    onStatus("Tidak ada aplikasi untuk membuka tautan $scheme")
                }
                return true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                onStatus("Halaman selesai dimuat")
            }
        }
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            enqueueDownload(
                webView = webView,
                context = appContext,
                slotId = slot.id,
                url = url,
                userAgent = userAgent.orEmpty(),
                contentDisposition = contentDisposition.orEmpty(),
                mimeType = mimeType.orEmpty()
            )
        }
        cache[slot.id] = webView
        webView.loadUrl(slot.url)
        return webView
    }

    fun destroySlot(slotId: String, deleteProfile: Boolean) {
        cache.remove(slotId)?.let { webView ->
            (webView.parent as? android.view.ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.destroy()
        }
        if (deleteProfile && isMultiProfileSupported) {
            runCatching { ProfileStore.getInstance().deleteProfile(slotId) }
        }
    }

    fun applyProxy(
        slot: AccountSlot,
        globalProxy: ProxyConfigData,
        callback: (String) -> Unit
    ) {
        if (!isProxyOverrideSupported) {
            callback("ProxyController tidak didukung WebView perangkat ini; konfigurasi hanya tersimpan.")
            return
        }
        val effective = when (slot.proxyMode) {
            ProxyMode.GLOBAL -> globalProxy
            ProxyMode.NONE -> ProxyConfigData(enabled = false)
            ProxyMode.MANUAL -> slot.proxy
        }
        val executor = Executor { command -> mainHandler.post(command) }
        runCatching {
            if (!effective.isValid) {
                ProxyController.getInstance().clearProxyOverride(executor) {
                    callback("Proxy WebView dimatikan untuk slot ${slot.name}.")
                }
            } else {
                val config = ProxyConfig.Builder()
                    .addProxyRule("${effective.host}:${effective.port}")
                    .addBypassRule("localhost")
                    .addDirect()
                    .build()
                ProxyController.getInstance().setProxyOverride(config, executor) {
                    callback(
                        "Proxy ${effective.host}:${effective.port} diterapkan. " +
                            "Catatan: ProxyController berlaku global untuk proses WebView, " +
                            "jadi proxy slot aktif terakhir yang dipakai."
                    )
                }
            }
        }.onFailure { error ->
            callback("Gagal menerapkan proxy: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun configureProfile(webView: WebView, slotId: String) {
        if (isMultiProfileSupported) {
            val profile = ProfileStore.getInstance().getOrCreateProfile(slotId)
            WebViewCompat.setProfile(webView, slotId)
            profile.cookieManager.setAcceptCookie(true)
            profile.cookieManager.setAcceptThirdPartyCookies(webView, true)
        } else {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(webView, true)
        }
    }

    private fun evictOldestIfNeeded() {
        while (cache.size >= MAX_WARM_WEBVIEWS) {
            val oldestId = cache.keys.firstOrNull() ?: return
            destroySlot(oldestId, deleteProfile = false)
        }
    }

    private fun enqueueDownload(
        webView: WebView,
        context: Context,
        slotId: String,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String
    ) {
        val scheme = Uri.parse(url).scheme?.lowercase()
        if (scheme == "blob" || scheme == "data") {
            startBlobOrDataDownload(webView, context, url, contentDisposition, mimeType)
            return
        }
        if (scheme != "http" && scheme != "https") {
            toast(context, "Skema unduhan $scheme belum didukung")
            return
        }
        runCatching {
            val fileName = guessFileName(url, contentDisposition, mimeType)
            val cookie = if (isMultiProfileSupported) {
                runCatching {
                    ProfileStore.getInstance().getProfile(slotId)?.cookieManager?.getCookie(url)
                }.getOrNull()
            } else {
                CookieManager.getInstance().getCookie(url)
            }
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                if (mimeType.isNotBlank()) setMimeType(mimeType)
                if (!cookie.isNullOrBlank()) addRequestHeader("Cookie", cookie)
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                setTitle(fileName)
                setDescription("Mengunduh dari AgentDeck Pro")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            toast(context, "Mengunduh $fileName")
        }.onFailure {
            toast(context, "Gagal memulai unduhan")
        }
    }

    private fun startBlobOrDataDownload(
        webView: WebView,
        context: Context,
        url: String,
        contentDisposition: String,
        mimeType: String
    ) {
        val cleanMime = mimeType.substringBefore(';').trim().ifBlank { "application/octet-stream" }
        val fileName = guessFileName(url, contentDisposition, cleanMime)
        val token = UUID.randomUUID().toString()
        synchronized(pendingDownloads) {
            pendingDownloads[token] = PendingDownload(fileName, cleanMime)
        }
        toast(context, "Mengunduh $fileName")
        val js = """
            (async function() {
              var token = ${JSONObject.quote(token)};
              try {
                var response = await fetch(${JSONObject.quote(url)});
                if (!response.ok) throw new Error('HTTP ' + response.status);
                var blob = await response.blob();
                var bytes = new Uint8Array(await blob.arrayBuffer());
                window.AgentDeckDownloadBridge.onStart(token, blob.type || '');
                var chunkSize = 196605;
                for (var i = 0; i < bytes.length; i += chunkSize) {
                  var slice = bytes.subarray(i, Math.min(i + chunkSize, bytes.length));
                  var binary = '';
                  for (var j = 0; j < slice.length; j += 32768) {
                    binary += String.fromCharCode.apply(
                      null,
                      slice.subarray(j, Math.min(j + 32768, slice.length))
                    );
                  }
                  window.AgentDeckDownloadBridge.onChunk(token, btoa(binary));
                }
                window.AgentDeckDownloadBridge.onFinish(token);
              } catch (e) {
                window.AgentDeckDownloadBridge.onError(
                  token,
                  String(e && e.message ? e.message : e)
                );
              }
            })();
        """.trimIndent()
        webView.post { webView.evaluateJavascript(js, null) }
    }

    private fun guessFileName(url: String, contentDisposition: String, mimeType: String): String {
        var candidate = Regex("""filename\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE)
            .find(contentDisposition)?.groupValues?.getOrNull(1)
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            ?: Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)
        if (candidate.isNullOrBlank()) {
            candidate = runCatching { URLUtil.guessFileName(url, contentDisposition, mimeType) }
                .getOrNull()
        }
        var fileName = candidate.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
            .trim('.')
        val generic = setOf("", "blob", "blob.bin", "data", "data.bin", "download", "download.bin")
        if (fileName.lowercase() in generic) {
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                ?: when (mimeType.lowercase()) {
                    "video/mp4" -> "mp4"
                    "image/png" -> "png"
                    "image/jpeg" -> "jpg"
                    "application/pdf" -> "pdf"
                    "application/zip" -> "zip"
                    else -> "bin"
                }
            fileName = "agentdeck-download-${System.currentTimeMillis()}.$extension"
        } else if (!fileName.contains('.')) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.let { extension ->
                fileName = "$fileName.$extension"
            }
        }
        return fileName
    }

    private fun beginDownload(context: Context, token: String, detectedMimeType: String?) {
        val original = synchronized(pendingDownloads) { pendingDownloads.remove(token) } ?: return
        val detectedMime = detectedMimeType.orEmpty().substringBefore(';').trim()
        val pending = if (original.mimeType == "application/octet-stream" && detectedMime.isNotBlank()) {
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(detectedMime)
            val adjustedName = if (extension != null && original.fileName.endsWith(".bin", true)) {
                original.fileName.dropLast(4) + "." + extension
            } else {
                original.fileName
            }
            PendingDownload(adjustedName, detectedMime)
        } else {
            original
        }

        runCatching {
            val active = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, pending.fileName)
                    put(MediaStore.Downloads.MIME_TYPE, pending.mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    values
                ) ?: error("Tidak dapat membuat file di Downloads")
                val output = context.contentResolver.openOutputStream(uri)
                    ?: error("Tidak dapat membuka file tujuan")
                ActiveDownload(pending.fileName, output, uri, null)
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                if (!dir.exists()) dir.mkdirs()
                var file = File(dir, pending.fileName)
                var index = 1
                while (file.exists()) {
                    val base = pending.fileName.substringBeforeLast('.', pending.fileName)
                    val ext = pending.fileName.substringAfterLast('.', "")
                    file = File(dir, if (ext.isBlank()) "$base ($index)" else "$base ($index).$ext")
                    index++
                }
                ActiveDownload(pending.fileName, FileOutputStream(file), null, file)
            }
            synchronized(activeDownloads) { activeDownloads[token] = active }
        }.onFailure {
            toast(context, "Gagal memulai unduhan blob")
        }
    }

    private fun writeChunk(token: String, base64Chunk: String) {
        val active = synchronized(activeDownloads) { activeDownloads[token] } ?: return
        runCatching {
            synchronized(active) {
                active.output.write(Base64.decode(base64Chunk, Base64.DEFAULT))
            }
        }.onFailure {
            active.writeFailed = true
        }
    }

    private fun finishDownload(context: Context, token: String) {
        val active = synchronized(activeDownloads) { activeDownloads.remove(token) } ?: return
        runCatching {
            check(!active.writeFailed) { "Sebagian data gagal ditulis" }
            synchronized(active) {
                active.output.flush()
                active.output.close()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && active.mediaStoreUri != null) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                context.contentResolver.update(active.mediaStoreUri, values, null, null)
            }
            toast(context, "Unduhan selesai: ${active.fileName}")
        }.onFailure {
            cleanup(context, active)
            toast(context, "Gagal menyelesaikan unduhan blob")
        }
    }

    private fun failDownload(context: Context, token: String, message: String?) {
        synchronized(pendingDownloads) { pendingDownloads.remove(token) }
        val active = synchronized(activeDownloads) { activeDownloads.remove(token) }
        if (active != null) cleanup(context, active)
        toast(
            context,
            if (message.isNullOrBlank()) "Gagal mengunduh file blob"
            else "Gagal mengunduh file blob: $message"
        )
    }

    private fun cleanup(context: Context, active: ActiveDownload) {
        runCatching { active.output.close() }
        active.mediaStoreUri?.let { uri ->
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
        active.legacyFile?.let { file -> runCatching { file.delete() } }
    }

    private fun toast(context: Context, message: String) {
        mainHandler.post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }

    private data class PendingDownload(val fileName: String, val mimeType: String)

    private class ActiveDownload(
        val fileName: String,
        val output: OutputStream,
        val mediaStoreUri: Uri?,
        val legacyFile: File?
    ) {
        @Volatile var writeFailed: Boolean = false
    }

    private inner class DownloadBridge(private val appContext: Context) {
        @JavascriptInterface
        fun onStart(token: String, detectedMimeType: String?) {
            beginDownload(appContext, token, detectedMimeType)
        }

        @JavascriptInterface
        fun onChunk(token: String, base64Chunk: String) {
            writeChunk(token, base64Chunk)
        }

        @JavascriptInterface
        fun onFinish(token: String) {
            finishDownload(appContext, token)
        }

        @JavascriptInterface
        fun onError(token: String, message: String?) {
            failDownload(appContext, token, message)
        }
    }

    companion object {
        private const val MAX_WARM_WEBVIEWS = 4
    }
}
