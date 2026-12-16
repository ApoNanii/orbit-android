package com.aponanii.orbit.platform

import android.content.Context
import com.aponanii.orbit.engine.PlayerProfile
import com.aponanii.orbit.engine.ProfileJsonCodec
import com.aponanii.orbit.engine.ProfileStore

/**
 * Sauvegarde locale native hors-ligne via SharedPreferences Android.
 * Persiste automatiquement campagne 100 niveaux, étoiles, records, Éclats,
 * améliorations, skins, thèmes, succès et réglages.
 */
class AndroidProfileStore(context: Context) : ProfileStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    override fun load(): PlayerProfile {
        val raw = try {
            prefs.getString(KEY_PROFILE, null)
        } catch (_: Throwable) {
            null
        }
        return ProfileJsonCodec.decode(raw)
    }

    @Synchronized
    override fun save(profile: PlayerProfile) {
        try {
            val encoded = ProfileJsonCodec.encode(profile)
            prefs.edit().putString(KEY_PROFILE, encoded).apply()
        } catch (_: Throwable) {
            // Protection stockage plein / lecture seule
        }
    }

    companion object {
        private const val PREFS_NAME = "orbit_android_save"
        private const val KEY_PROFILE = "profile_v1"
    }
}
