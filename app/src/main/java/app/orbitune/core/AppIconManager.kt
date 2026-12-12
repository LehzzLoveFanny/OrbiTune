package app.orbitune.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import app.orbitune.R
import app.orbitune.data.model.AppIconVariant

object AppIconManager {
    @DrawableRes
    fun drawableRes(variant: AppIconVariant): Int = when (variant) {
        AppIconVariant.DEFAULT -> R.drawable.orbitune_icon
        AppIconVariant.LIGHT_MODE -> R.drawable.orbitune_icon_light
        AppIconVariant.ESPRESSO -> R.drawable.orbitune_icon_espresso
        AppIconVariant.COBALT -> R.drawable.orbitune_icon_cobalt
        AppIconVariant.MATCHA -> R.drawable.orbitune_icon_matcha
        AppIconVariant.ARCTIC_ICE -> R.drawable.orbitune_icon_arctic_ice
        AppIconVariant.LIQUID_CHROME -> R.drawable.orbitune_icon_liquid_chrome
        AppIconVariant.CRIMSON -> R.drawable.orbitune_icon_crimson
        AppIconVariant.SUNSET -> R.drawable.orbitune_icon_sunset
        AppIconVariant.MATRIX -> R.drawable.orbitune_icon_matrix
        AppIconVariant.OBSIDIAN_GOLD -> R.drawable.orbitune_icon_obsidian_gold
        AppIconVariant.CYBER_NEON -> R.drawable.orbitune_icon_cyber_neon
    }

    fun resolveActiveIcon(context: Context): AppIconVariant {
        val pm = context.packageManager
        val pkg = context.packageName
        AppIconVariant.entries.forEach { variant ->
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, variant.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return variant
            }
        }
        val defaultState = runCatching {
            pm.getComponentEnabledSetting(ComponentName(pkg, AppIconVariant.DEFAULT.aliasClassName))
        }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        return if (defaultState != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
            AppIconVariant.DEFAULT
        } else {
            AppIconVariant.DEFAULT
        }
    }

    fun applyIcon(context: Context, variant: AppIconVariant): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        var anyError = false

        // Enable target alias first so the launcher always has an active entry point.
        val targetComponent = ComponentName(pkg, variant.aliasClassName)
        runCatching {
            val current = pm.getComponentEnabledSetting(targetComponent)
            val alreadyEnabled = current == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (variant == AppIconVariant.DEFAULT && current == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (!alreadyEnabled) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }.onFailure { anyError = true }

        AppIconVariant.entries.forEach { other ->
            if (other == variant) return@forEach
            val component = ComponentName(pkg, other.aliasClassName)
            runCatching {
                val current = pm.getComponentEnabledSetting(component)
                val alreadyDisabled = current == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                    (other != AppIconVariant.DEFAULT && current == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                if (!alreadyDisabled) {
                    pm.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }.onFailure { anyError = true }
        }
        return !anyError
    }
}
