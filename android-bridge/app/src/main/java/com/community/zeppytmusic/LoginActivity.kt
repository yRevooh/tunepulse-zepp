package com.community.zeppytmusic

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0B0B"))
        }

        val doneBtn = Button(this).apply {
            text = "Concluir Login e Voltar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#E60023"))
            setPadding(24, 28, 24, 28)
            setOnClickListener { saveAndFinish() }
        }
        root.addView(
            doneBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url != null && url.startsWith("https://music.youtube.com")) {
                        val cookie = CookieManager.getInstance().getCookie("https://music.youtube.com").orEmpty()
                        if (AuthStore.extractSapisid(cookie).isNotEmpty()) {
                            AuthStore.saveCookie(this@LoginActivity, cookie)
                            doneBtn.text = "Conta conectada! Toque para voltar"
                        }
                    }
                }
            }
            loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F")
        }

        root.addView(
            webView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
    }

    private fun saveAndFinish() {
        val cookie = CookieManager.getInstance().getCookie("https://music.youtube.com").orEmpty()
        if (AuthStore.extractSapisid(cookie).isNotEmpty()) {
            AuthStore.saveCookie(this, cookie)
            Toast.makeText(this, "Conta YouTube Music conectada!", Toast.LENGTH_SHORT).show()
            finish()
        } else {
            Toast.makeText(this, "Termine o login no YouTube Music primeiro", Toast.LENGTH_SHORT).show()
        }
    }
}
