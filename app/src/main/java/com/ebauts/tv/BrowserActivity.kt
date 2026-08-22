package com.ebauts.tv

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity

/**
 * A minimal in-app browser. Android's WebView is built on Chromium (the
 * same engine Chrome uses), so this gets Chrome-grade rendering and JS
 * support without bundling a separate browser binary.
 */
class BrowserActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_START_URL = "extra_start_url"
        private const val DEFAULT_URL = "https://www.google.com"
    }

    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var loadProgress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_browser)

        webView = findViewById(R.id.webView)
        addressBar = findViewById(R.id.addressBar)
        loadProgress = findViewById(R.id.loadProgress)

        setupWebView()
        setupControls()

        val startUrl = intent.getStringExtra(EXTRA_START_URL) ?: DEFAULT_URL
        loadUrl(startUrl)
    }

    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                addressBar.setText(url)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                loadProgress.progress = newProgress
                loadProgress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }
    }

    private fun setupControls() {
        findViewById<ImageButton>(R.id.backButton).setOnClickListener {
            if (webView.canGoBack()) webView.goBack()
        }

        findViewById<ImageButton>(R.id.forwardButton).setOnClickListener {
            if (webView.canGoForward()) webView.goForward()
        }

        findViewById<ImageButton>(R.id.reloadButton).setOnClickListener {
            webView.reload()
        }

        addressBar.setOnEditorActionListener { _, actionId, event ->
            val isGo = actionId == EditorInfo.IME_ACTION_GO ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            if (isGo) {
                loadUrl(addressBar.text.toString().trim())
                true
            } else {
                false
            }
        }
    }

    private fun loadUrl(input: String) {
        if (input.isEmpty()) return

        val looksLikeUrl = input.contains(".") && !input.contains(" ")
        val url = when {
            input.startsWith("http://") || input.startsWith("https://") -> input
            looksLikeUrl -> "https://$input"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(input)}"
        }

        webView.loadUrl(url)
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
