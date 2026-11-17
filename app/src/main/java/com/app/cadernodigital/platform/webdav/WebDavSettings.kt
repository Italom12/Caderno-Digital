package com.app.cadernodigital.platform.webdav

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Onde o WebDAV fica configurado: endereço e usuário em SharedPreferences; a senha só cifrada,
 * com uma chave AES do Android Keystore (que nunca sai do aparelho). A senha nunca vai para
 * log, backup de configurações ou Git. Também guarda [uuid] e [lastModifiedAt] da configuração.
 */
object WebDavSettings {
    private const val PREFS = "caderno_webdav"
    private const val KEY_URL = "endereco"
    private const val KEY_USER = "usuario"
    private const val KEY_PASS = "senha_cifrada"
    private const val KEY_IV = "senha_iv"
    private const val KEY_AUTO = "junto_do_automatico"
    private const val KEY_LAST = "ultimo_envio"
    private const val KEY_UUID = "uuid"
    private const val KEY_MODIFIED = "lastModifiedAt"
    private const val ALIAS = "caderno_webdav_senha"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    class Config(val url: String, val user: String, val password: String)

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun url(ctx: Context): String = prefs(ctx).getString(KEY_URL, "").orEmpty()
    fun user(ctx: Context): String = prefs(ctx).getString(KEY_USER, "").orEmpty()
    fun hasPassword(ctx: Context): Boolean = prefs(ctx).contains(KEY_PASS)
    fun configured(ctx: Context): Boolean = url(ctx).isNotBlank() && user(ctx).isNotBlank() && hasPassword(ctx)

    /** Mandar ao WebDAV também o backup automático (quando ele roda). */
    fun withAuto(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO, false)
    fun setWithAuto(ctx: Context, on: Boolean) = touch(ctx) { putBoolean(KEY_AUTO, on) }

    fun lastUpload(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST, 0L)
    fun setLastUpload(ctx: Context, at: Long) = prefs(ctx).edit().putLong(KEY_LAST, at).apply()

    /** A configuração completa, com a senha decifrada; null se faltar algo ou a chave sumir. */
    fun load(ctx: Context): Config? {
        val url = url(ctx).ifBlank { return null }
        val user = user(ctx).ifBlank { return null }
        val pass = password(ctx) ?: return null
        return Config(url, user, pass)
    }

    /** Guarda endereço e usuário; a senha só muda quando [password] não é null. */
    fun save(ctx: Context, url: String, user: String, password: String?) {
        val enc = password?.let { encrypt(it) }
        touch(ctx) {
            putString(KEY_URL, url.trim()).putString(KEY_USER, user.trim())
            if (enc != null) putString(KEY_PASS, enc.first).putString(KEY_IV, enc.second)
        }
    }

    /** Esquece o servidor (só a configuração; os backups no servidor e no aparelho continuam). */
    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY_URL).remove(KEY_USER).remove(KEY_PASS).remove(KEY_IV).remove(KEY_AUTO).remove(KEY_LAST)
            .putLong(KEY_MODIFIED, System.currentTimeMillis()).apply()
        runCatching { KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(ALIAS) }
    }

    private inline fun touch(ctx: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        val p = prefs(ctx)
        p.edit().apply {
            if (!p.contains(KEY_UUID)) putString(KEY_UUID, java.util.UUID.randomUUID().toString())
            putLong(KEY_MODIFIED, System.currentTimeMillis())
            block()
        }.apply()
    }

    private fun password(ctx: Context): String? = runCatching {
        val p = prefs(ctx)
        val data = Base64.decode(p.getString(KEY_PASS, null) ?: return null, Base64.NO_WRAP)
        val iv = Base64.decode(p.getString(KEY_IV, null) ?: return null, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(c.doFinal(data), Charsets.UTF_8)
    }.getOrNull()

    /** (cifrado, iv) em Base64. */
    private fun encrypt(plain: String): Pair<String, String> {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val out = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(out, Base64.NO_WRAP) to Base64.encodeToString(c.iv, Base64.NO_WRAP)
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }
}
