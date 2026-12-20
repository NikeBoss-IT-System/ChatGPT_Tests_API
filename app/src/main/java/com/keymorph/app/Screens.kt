package com.keymorph.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// ───────────────────────── Ввод ключа ─────────────────────────

private fun detect(key: String, manual: Provider?, base: String): Pair<Pending?, String?> {
    val list: List<Provider> = when {
        manual == null -> Providers.candidates(key)
        manual.id == "custom" -> listOf(manual.copy(baseUrl = base.trim().trimEnd('/')))
        else -> listOf(manual)
    }
    var netError: String? = null
    for (p in list) {
        when (val r = Net.check(p, key)) {
            is Check.Ok -> {
                val custom = p.id == "custom"
                val provider = if (custom) Providers.CUSTOM else p
                return Pending(provider, key, r.models, if (custom) p.baseUrl else "") to null
            }
            is Check.Fail -> netError = r.msg
            Check.BadKey -> {}
        }
    }
    return if (netError != null) null to "Не удалось проверить ключ: $netError"
    else null to "Ключ не подошёл ни к одной известной нейросети. Выберите сервис вручную."
}

@Composable
fun KeyScreen(style: Style, onAccepted: (Pending) -> Unit) {
    var key by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var manualOpen by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf<Provider?>(null) }
    var menu by remember { mutableStateOf(false) }
    var base by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        BrandAnimation(style, Modifier.fillMaxSize().alpha(0.35f))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("KeyMorph", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(
                "Вставьте API-ключ любой нейросети. Приложение определит её, перезапустится и превратится в её стиль.",
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.trim(); error = null },
                label = { Text("API-ключ") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "скрыть" else "показать") } }
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { manualOpen = !manualOpen }) {
                Text(if (manualOpen) "Определять автоматически" else "Указать сервис вручную")
            }
            if (manualOpen) {
                Box {
                    OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(manual?.name ?: "Выбрать сервис")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Providers.all.forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = { manual = p; menu = false })
                        }
                    }
                }
                if (manual?.id == "custom") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = base,
                        onValueChange = { base = it },
                        label = { Text("Адрес API, например https://host/v1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        val (res, err) = withContext(Dispatchers.IO) {
                            detect(key, if (manualOpen) manual else null, base)
                        }
                        busy = false
                        if (res != null) onAccepted(res) else {
                            error = err
                            manualOpen = true
                        }
                    }
                },
                enabled = key.length >= 8 && !busy && !(manualOpen && manual == null),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(style.corner.dp)
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("Подключить", fontSize = 16.sp)
            }
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Color(0xFFFF6B6B))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Ключ хранится только на этом телефоне и отправляется только в API выбранной нейросети.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        }
    }
}

// ───────────────────────── Выбор / создание стиля ─────────────────────────

private fun hsv(h: Float, s: Float, v: Float): Long =
    android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)).toLong() and 0xFFFFFFFFL

private fun buildStyle(name: String, hue: Float, dark: Boolean, anim: AnimKind, corner: Int): Style {
    val title = name.ifBlank { "Мой стиль" }
    return if (dark) {
        Style("custom", title, hsv(hue, 0.7f, 0.10f), hsv(hue, 0.6f, 0.28f), hsv(hue, 0.65f, 1f), 0xFFF2F2F7, anim, corner, true)
    } else {
        Style("custom", title, hsv(hue, 0.05f, 0.98f), hsv(hue, 0.12f, 0.92f), hsv(hue, 0.8f, 0.75f), 0xFF16162A, anim, corner, false)
    }
}

private val animNames = mapOf(
    AnimKind.WAVES to "Волны", AnimKind.BURST to "Лучи", AnimKind.SPARKLE to "Звёзды",
    AnimKind.RING to "Кольца", AnimKind.STREAK to "Полосы", AnimKind.NEURAL to "Нейросеть", AnimKind.ORBIT to "Орбиты"
)

@Composable
private fun StyleCard(s: Style, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(s.corner.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(s.bg1.c(), s.bg2.c())))
            .border(BorderStroke(if (selected) 3.dp else 1.dp, if (selected) s.accent.c() else Color.White.copy(alpha = 0.2f)), shape)
            .clickable(onClick = onClick)
    ) {
        BrandAnimation(s, Modifier.fillMaxSize())
        Text(
            s.title,
            color = s.text.c(),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
        )
    }
}

@Composable
fun StyleScreen(current: Style, title: String, onPick: (Style) -> Unit, onBack: () -> Unit) {
    var draft by remember { mutableStateOf(Styles.PRESETS[0]) }
    var name by remember { mutableStateOf("") }
    var hue by remember { mutableStateOf(260f) }
    var dark by remember { mutableStateOf(true) }
    var anim by remember { mutableStateOf(AnimKind.NEURAL) }
    var corner by remember { mutableStateOf(18f) }

    fun custom() {
        draft = buildStyle(name, hue, dark, anim, corner.toInt())
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Выберите стиль", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            if (title.isNotBlank()) "У «$title» нет собственного приложения. Выберите готовый стиль или создайте свой."
            else "Выберите готовый стиль или создайте свой."
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Styles.PRESETS.forEach { p ->
                StyleCard(p, draft.id == p.id, { draft = p }, Modifier.size(width = 150.dp, height = 110.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Создать свой", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; custom() },
            label = { Text("Название") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text("Цвет")
        Slider(value = hue, onValueChange = { hue = it; custom() }, valueRange = 0f..360f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Тёмная тема", Modifier.weight(1f))
            Switch(checked = dark, onCheckedChange = { dark = it; custom() })
        }
        Spacer(Modifier.height(8.dp))
        Text("Анимация")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimKind.values().forEach { a ->
                FilterChip(
                    selected = anim == a,
                    onClick = { anim = a; custom() },
                    label = { Text(animNames[a] ?: a.name) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Скругление углов")
        Slider(value = corner, onValueChange = { corner = it; custom() }, valueRange = 0f..32f)
        Spacer(Modifier.height(12.dp))
        Text("Предпросмотр")
        Spacer(Modifier.height(8.dp))
        StyleCard(draft, true, {}, Modifier.fillMaxWidth().height(160.dp))
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { onPick(draft) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(current.corner.dp)
        ) { Text("Применить", fontSize = 16.sp) }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Назад") }
    }
}

// ───────────────────────── Заставка ─────────────────────────

@Composable
fun SplashScreen(style: Style, name: String, onDone: () -> Unit) {
    val fade by animateFloatAsState(1f, tween(1400), label = "fade")
    LaunchedEffect(Unit) {
        delay(3400)
        onDone()
    }
    Box(
        Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
        contentAlignment = Alignment.Center
    ) {
        BrandAnimation(style, Modifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(fade)) {
            Text(
                style.title.takeIf { it != "Мой стиль" && it != "KeyMorph" } ?: name,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = style.text.c()
            )
            Text(name, color = style.text.c().copy(alpha = 0.7f))
        }
        Text(
            "Нажмите, чтобы пропустить",
            fontSize = 12.sp,
            color = style.text.c().copy(alpha = 0.5f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
        )
    }
}

// ───────────────────────── Чат ─────────────────────────

@Composable
fun ChatScreen(store: Store, style: Style, onChangeStyle: () -> Unit, onReset: () -> Unit) {
    val provider = remember { store.provider()!! }
    val key = remember { store.key!! }
    var model by remember { mutableStateOf(store.model ?: provider.defaultModel) }
    var models by remember { mutableStateOf(listOf(model)) }
    var modelMenu by remember { mutableStateOf(false) }
    var mainMenu by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val msgs = remember { mutableStateListOf<Msg>() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.IO) { Net.check(provider, key) }
        if (r is Check.Ok && r.models.isNotEmpty()) {
            models = r.models
            if (model !in models) model = models.first()
        }
    }
    LaunchedEffect(msgs.size, busy) {
        val count = msgs.size + if (busy) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    fun send() {
        val t = input.trim()
        if (t.isEmpty() || busy) return
        input = ""
        msgs.add(Msg("user", t))
        busy = true
        val snapshot = msgs.toList()
        val usedModel = model
        scope.launch {
            val r = withContext(Dispatchers.IO) { Net.chat(provider, key, usedModel, snapshot) }
            r.onSuccess {
                val secs = it.millis / 1000.0
                val tps = if (it.tokens > 0 && it.millis > 0) it.tokens * 1000.0 / it.millis else 0.0
                val meta = buildString {
                    append(usedModel)
                    append(" · ").append(String.format(Locale.US, "%.1f с", secs))
                    if (it.tokens > 0) append(" · ").append(it.tokens).append(" ток.")
                    if (tps > 0) append(" · ").append(String.format(Locale.US, "%.0f ток/с", tps))
                }
                msgs.add(Msg("assistant", it.text, meta))
            }.onFailure {
                msgs.add(Msg("assistant", it.message ?: "Ошибка", error = true))
            }
            busy = false
        }
    }

    val shape = RoundedCornerShape(style.corner.dp)

    Column(Modifier.fillMaxSize().imePadding()) {
        // Шапка с анимацией бренда
        Box(Modifier.fillMaxWidth().height(110.dp)) {
            BrandAnimation(style, Modifier.fillMaxSize().alpha(0.7f))
            Row(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(provider.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Box {
                        TextButton(onClick = { modelMenu = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                            Text("$model ▾", maxLines = 1)
                        }
                        DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                            models.forEach { m ->
                                DropdownMenuItem(text = { Text(m) }, onClick = {
                                    model = m
                                    store.model = m
                                    modelMenu = false
                                })
                            }
                        }
                    }
                }
                Box {
                    TextButton(onClick = { mainMenu = true }) { Text("⋮", fontSize = 26.sp) }
                    DropdownMenu(expanded = mainMenu, onDismissRequest = { mainMenu = false }) {
                        DropdownMenuItem(text = { Text("Сменить стиль") }, onClick = { mainMenu = false; onChangeStyle() })
                        DropdownMenuItem(text = { Text("Очистить чат") }, onClick = { mainMenu = false; msgs.clear() })
                        DropdownMenuItem(text = { Text("Сбросить ключ") }, onClick = { mainMenu = false; onReset() })
                    }
                }
            }
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (msgs.isEmpty()) {
                item {
                    Text(
                        "Напишите сообщение. Под каждым ответом видно время и скорость генерации.",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            items(msgs) { m ->
                val mine = m.role == "user"
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = shape,
                        color = when {
                            m.error -> Color(0xFF5A1A1A)
                            mine -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier.padding(start = if (mine) 40.dp else 0.dp, end = if (mine) 0.dp else 40.dp)
                    ) {
                        Text(
                            m.text,
                            modifier = Modifier.padding(12.dp),
                            color = when {
                                m.error -> Color(0xFFFFB4B4)
                                mine -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    if (m.meta.isNotEmpty()) {
                        Text(
                            m.meta,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                        )
                    }
                }
            }
            if (busy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Думает…", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Сообщение") },
                modifier = Modifier.weight(1f),
                shape = shape,
                maxLines = 5
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { send() }, enabled = input.isNotBlank() && !busy, shape = shape, modifier = Modifier.height(56.dp)) {
                Text("➤", fontSize = 18.sp)
            }
        }
    }
}
