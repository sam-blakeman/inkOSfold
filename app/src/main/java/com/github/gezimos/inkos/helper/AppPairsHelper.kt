package com.github.gezimos.inkos.helper

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.github.gezimos.inkos.data.Prefs
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * A side-by-side multi-window pair designed for foldable inner displays (e.g. Honor Magic V6).
 */
data class AppPair(
    val id: String,
    val label: String,
    val primaryPackage: String,
    val secondaryPackage: String
)

object AppPairsHelper {
    private const val TAG = "AppPairsHelper"
    private const val MAX_PAIRS = 6
    private val gson = Gson()
    private val pairListType = object : TypeToken<List<AppPair>>() {}.type

    fun loadPairs(context: Context): List<AppPair> {
        return parsePairs(Prefs(context).pdaAppPairsJson)
    }

    fun savePairs(context: Context, pairs: List<AppPair>) {
        Prefs(context).pdaAppPairsJson = serializePairs(pairs.take(MAX_PAIRS))
    }

    fun addPair(context: Context, primaryPkg: String, secondaryPkg: String, label: String): List<AppPair> {
        val current = loadPairs(context).toMutableList()
        val id = "${primaryPkg}|${secondaryPkg}"
        current.removeAll { it.id == id }
        val resolvedLabel = label.trim().ifBlank {
            "${resolveLabel(context, primaryPkg)} + ${resolveLabel(context, secondaryPkg)}"
        }
        current.add(0, AppPair(id = id, label = resolvedLabel, primaryPackage = primaryPkg, secondaryPackage = secondaryPkg))
        val trimmed = current.take(MAX_PAIRS)
        savePairs(context, trimmed)
        return trimmed
    }

    fun removePair(context: Context, pairId: String): List<AppPair> {
        val updated = loadPairs(context).filterNot { it.id == pairId }
        savePairs(context, updated)
        return updated
    }

    fun parsePairs(json: String?): List<AppPair> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val parsed: List<AppPair>? = gson.fromJson(json, pairListType)
            parsed?.filter { it.primaryPackage.isNotBlank() && it.secondaryPackage.isNotBlank() } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializePairs(pairs: List<AppPair>): String {
        return gson.toJson(pairs)
    }

    /**
     * Launches a single app into an adjacent multi-window split pane.
     */
    fun launchInSplitScreen(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        )
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Adjacent split launch failed for $packageName", e)
            false
        }
    }

    /**
     * Launches two apps side-by-side: primary first, followed by secondary with FLAG_ACTIVITY_LAUNCH_ADJACENT.
     */
    fun launchAppPair(context: Context, pair: AppPair): Boolean {
        val primaryIntent = context.packageManager.getLaunchIntentForPackage(pair.primaryPackage) ?: return false
        val secondaryIntent = context.packageManager.getLaunchIntentForPackage(pair.secondaryPackage) ?: return false

        primaryIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        secondaryIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        )

        return try {
            context.startActivity(primaryIntent)
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    context.startActivity(secondaryIntent)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to launch secondary pair app ${pair.secondaryPackage}", e)
                }
            }, 240L)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to launch app pair ${pair.label}", e)
            false
        }
    }

    private fun resolveLabel(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }
}
