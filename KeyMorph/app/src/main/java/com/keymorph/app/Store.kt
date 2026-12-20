package com.keymorph.app

import android.content.Context

/** Локальное хранилище: ключ, провайдер, модель и стиль. Никакой регистрации и сервера. */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("keymorph", Context.MODE_PRIVATE)

    var key: String?
        get() = sp.getString("key", null)
        set(v) = sp.edit().putString("key", v).apply()

    var providerId: String?
        get() = sp.getString("provider", null)
        set(v) = sp.edit().putString("provider", v).apply()

    var customBase: String
        get() = sp.getString("customBase", "") ?: ""
        set(v) = sp.edit().putString("customBase", v).apply()

    var model: String?
        get() = sp.getString("model", null)
        set(v) = sp.edit().putString("model", v).apply()

    var style: Style?
        get() = Style.fromJson(sp.getString("style", null))
        set(v) = sp.edit().putString("style", v?.toJson()).apply()

    fun provider(): Provider? {
        val p = Providers.byId(providerId) ?: return null
        return if (p.id == "custom") p.copy(baseUrl = customBase, defaultModel = model ?: "") else p
    }

    fun clear() = sp.edit().clear().apply()
}
