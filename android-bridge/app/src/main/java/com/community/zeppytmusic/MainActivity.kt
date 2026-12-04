package com.community.zeppytmusic

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.webkit.CookieManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusTv: TextView
    private lateinit var lastEventTv: TextView
    private lateinit var permSummaryTv: TextView
    private lateinit var loginBtn: Button
    private val handler = Handler(Looper.getMainLooper())

    private val refreshRunnable = object : Runnable {
        override fun run() {
            updateUi()
            handler.postDelayed(this, 1500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        requestRuntimePermissions()
        startBridgeService()
    }

    override fun onResume() {
        super.onResume()
        startBridgeService()
        updateUi()
        handler.post(refreshRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refreshRunnable)
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0B0B"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
        }

        val title = TextView(this).apply {
            text = "Zepp YT Bridge"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "YouTube Music Bridge for Zepp OS (Open Source)"
            textSize = 13f
            setTextColor(Color.parseColor("#AAAAAA"))
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 8, 0, 28)
        }
        root.addView(subtitle)

        statusTv = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#55FF88"))
            setPadding(24, 20, 24, 10)
            background = cardBg("#161616")
        }
        root.addView(statusTv)

        lastEventTv = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#CCCCCC"))
            setPadding(24, 10, 24, 20)
        }
        root.addView(lastEventTv)

        permSummaryTv = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(24, 20, 24, 20)
            background = cardBg("#161616")
        }
        val lpPerm = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 16; bottomMargin = 24 }
        root.addView(permSummaryTv, lpPerm)

        loginBtn = makeButton("1. Entrar no YouTube Music (Sua Conta)", "#E60023") {
            if (AuthStore.isLoggedIn(this)) {
                AuthStore.clear(this)
                CookieManager.getInstance().removeAllCookies(null)
                updateUi()
            } else {
                startActivity(Intent(this, LoginActivity::class.java))
            }
        }
        root.addView(loginBtn)

        root.addView(makeButton("2. Permitir Microfone e Notificacoes", "#262626") {
            requestRuntimePermissions()
        })

        root.addView(makeButton("3a. Liberar Configuracao Restrita (Android 14+)", "#332200") {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        })

        root.addView(makeButton("3b. Ativar Controle de Midia (Notificacoes)", "#262626") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })

        root.addView(makeButton("4. Permitir Trocar Musicas (Sobrepor Apps)", "#262626") {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        })

        root.addView(makeButton("5. Liberar Bateria em 2o Plano", "#262626") {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        })

        root.addView(makeButton("Testar Play / Pause agora", "#1B4D2E") {
            val res = MediaNotificationListener.dispatchCommand(this, "playpause")
            BridgeService.lastEvent = "Teste manual: $res"
            updateUi()
        })

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun cardBg(hex: String): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(hex))
            cornerRadius = 26f
        }
    }

    private fun makeButton(label: String, hex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = cardBg(hex)
            setPadding(24, 24, 24, 24)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            setOnClickListener { onClick() }
        }
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        startBridgeService()
        updateUi()
    }

    private fun startBridgeService() {
        val svc = Intent(this, BridgeService::class.java)
        ContextCompat.startForegroundService(this, svc)
    }

    private fun updateUi() {
        val loggedIn = AuthStore.isLoggedIn(this)
        val micOk = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
        val mediaOk = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        val overlayOk = Settings.canDrawOverlays(this)
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val battOk = pm.isIgnoringBatteryOptimizations(packageName)

        loginBtn.text = if (loggedIn) {
            "Conta Conectada (Toque para Sair)"
        } else {
            "1. Entrar no YouTube Music (Sua Conta)"
        }
        loginBtn.background = cardBg(if (loggedIn) "#1E3A2F" else "#E60023")

        statusTv.text = if (BridgeService.isRunning) {
            "ATIVO em 127.0.0.1:${BridgeService.PORT}"
        } else {
            "Iniciando servico..."
        }
        lastEventTv.text = "Ultimo evento: ${BridgeService.lastEvent}"

        permSummaryTv.text = buildString {
            append(if (loggedIn) "[OK] Conta YouTube Music conectada\n" else "[FALTA] Login YouTube Music (botao 1)\n")
            append(if (notifOk && micOk) "[OK] Microfone e Notificacoes\n" else "[FALTA] Microfone/Notificacoes (botao 2)\n")
            append(if (mediaOk) "[OK] Controle de Midia (Play/Pause/Setas)\n" else "[FALTA] Controle de Midia (botoes 3a/3b)\n")
            append(if (overlayOk) "[OK] Trocar musicas em 2o plano\n" else "[FALTA] Sobrepor apps (botao 4)\n")
            append(if (battOk) "[OK] Bateria livre em 2o plano" else "[OPCIONAL] Liberar bateria (botao 5)")
        }
    }
}
