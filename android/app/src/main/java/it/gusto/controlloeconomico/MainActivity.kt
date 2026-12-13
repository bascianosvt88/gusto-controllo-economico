package it.gusto.controlloeconomico

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var pendingBackup: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                return url != null && !url.startsWith("https://bascianosvt88.github.io/")
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(BackupBridge(), "AndroidBackup")
        webView.loadUrl("https://bascianosvt88.github.io/gusto-controllo-economico/")
    }

    inner class BackupBridge {
        @JavascriptInterface
        fun loadData(): String {
            return getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString(DATA_KEY, "") ?: ""
        }

        @JavascriptInterface
        fun saveData(json: String): Boolean {
            return try {
                JSONObject(json)
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .edit()
                    .putString(DATA_KEY, json)
                    .commit()
            } catch (e: Exception) {
                false
            }
        }

        @JavascriptInterface
        fun saveBackup(json: String, filename: String) {
            runOnUiThread {
                pendingBackup = json
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, filename)
                }
                startActivityForResult(intent, REQUEST_CREATE_BACKUP)
            }
        }

        @JavascriptInterface
        fun openBackup() {
            runOnUiThread {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                }
                startActivityForResult(intent, REQUEST_OPEN_BACKUP)
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK) {
            val uri: Uri? = data?.data
            if (uri != null && requestCode == REQUEST_CREATE_BACKUP) {
                try {
                    contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                        it.write(pendingBackup)
                    } ?: throw IllegalStateException("Impossibile aprire il file")
                    Toast.makeText(this, "Backup salvato correttamente", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Errore durante il salvataggio: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            } else if (uri != null && requestCode == REQUEST_OPEN_BACKUP) {
                try {
                    val json = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("Impossibile leggere il file")
                    webView.evaluateJavascript("window.applyAndroidBackup(${JSONObject.quote(json)})", null)
                } catch (e: Exception) {
                    Toast.makeText(this, "Errore durante la lettura: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
        if (requestCode == REQUEST_CREATE_BACKUP) pendingBackup = ""
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    companion object {
        private const val REQUEST_CREATE_BACKUP = 7301
        private const val REQUEST_OPEN_BACKUP = 7302
        private const val PREFS_NAME = "gusto_controllo_economico"
        private const val DATA_KEY = "movimenti_economici_v1"
    }
}
