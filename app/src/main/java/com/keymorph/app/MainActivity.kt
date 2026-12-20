package com.keymorph.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(applicationContext)
        setContent { App(store, this) }
    }
}

/** Полный перезапуск приложения: новый процесс, чтобы стиль и анимация применились с нуля. */
fun restartApp(activity: Activity) {
    val intent = activity.packageManager.getLaunchIntentForPackage(activity.packageName)!!
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    activity.startActivity(intent)
    activity.finishAffinity()
    Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 300)
}

@Composable
fun KeyMorphTheme(style: Style, content: @Composable () -> Unit) {
    val accent = style.accent.c()
    val text = style.text.c()
    val scheme = if (style.dark) {
        darkColorScheme(
            primary = accent, onPrimary = style.bg1.c(),
            background = style.bg1.c(), onBackground = text,
            surface = style.bg2.c(), onSurface = text,
            surfaceVariant = style.bg2.c(), onSurfaceVariant = text,
            secondaryContainer = accent, onSecondaryContainer = style.bg1.c()
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = 0xFFFFFFFF.c(),
            background = style.bg1.c(), onBackground = text,
            surface = style.bg2.c(), onSurface = text,
            surfaceVariant = style.bg2.c(), onSurfaceVariant = text,
            secondaryContainer = accent, onSecondaryContainer = 0xFFFFFFFF.c()
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

private enum class Screen { KEY, STYLE, SPLASH, CHAT }

@Composable
fun App(store: Store, activity: Activity) {
    val configured = store.key != null && store.provider() != null
    var screen by remember { mutableStateOf(if (configured) Screen.SPLASH else Screen.KEY) }
    var style by remember { mutableStateOf(store.style ?: Styles.NEUTRAL) }
    // Ключ, прошедший проверку, но ещё не сохранённый (ждём выбор стиля).
    var pending by remember { mutableStateOf<Pending?>(null) }

    KeyMorphTheme(style) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(style.bg1.c(), style.bg2.c())))
                .systemBarsPadding()
        ) {
            when (screen) {
                Screen.KEY -> KeyScreen(style) { p ->
                    pending = p
                    if (p.provider.style != null) {
                        commit(store, p, p.provider.style)
                        restartApp(activity)
                    } else {
                        screen = Screen.STYLE
                    }
                }

                Screen.STYLE -> StyleScreen(
                    current = style,
                    title = pending?.provider?.name ?: "",
                    onPick = { s ->
                        val p = pending
                        if (p != null) {
                            // Новый ключ: сохраняем и перезапускаем приложение.
                            commit(store, p, s)
                            restartApp(activity)
                        } else {
                            // Смена стиля из чата: применяем сразу и показываем заставку.
                            store.style = s
                            style = s
                            screen = Screen.SPLASH
                        }
                    },
                    onBack = if (pending != null) ({ pending = null; screen = Screen.KEY }) else ({ screen = Screen.CHAT })
                )

                Screen.SPLASH -> SplashScreen(style, store.provider()?.name ?: "") { screen = Screen.CHAT }

                Screen.CHAT -> ChatScreen(
                    store = store,
                    style = style,
                    onChangeStyle = { pending = null; screen = Screen.STYLE },
                    onReset = {
                        store.clear()
                        restartApp(activity)
                    }
                )
            }
        }
    }
}

data class Pending(val provider: Provider, val key: String, val models: List<String>, val customBase: String = "")

private fun commit(store: Store, p: Pending, style: Style) {
    store.key = p.key
    store.providerId = p.provider.id
    store.customBase = p.customBase
    store.model = p.models.firstOrNull() ?: p.provider.defaultModel
    store.style = style
}
