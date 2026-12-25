/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.patches.tiktok.misc.theme

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.AccessFlags
import app.morphe.patches.shared.compat.AppCompatibilities

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lapp/morphe/extension/tiktok/theme/Material3ExpressiveHook;"

/**
 * Matches Application.onCreate() in TikTok's main Application subclass.
 * Using the framework Application entry point avoids brittle obfuscated
 * TikTok Tux/Lynx class names that shift on every release.
 */
internal val applicationOnCreateFingerprint = fingerprint {
    accessFlags(AccessFlags.PUBLIC)
    returns("V")
    parameters()
    custom { method, classDef ->
        method.name == "onCreate" &&
            (classDef.superclass == "Landroid/app/Application;" ||
                classDef.type.endsWith("AwemeHostApplication;") ||
                classDef.type.endsWith("TikTokApplication;"))
    }
}

private val material3ExpressiveResourcePatch = resourcePatch(
    description = "Applies Material 3 Expressive corner radii and fallback tonal color tokens to XML resources.",
) {
    execute {
        val dimensFile = get("res/values/dimens.xml")
        if (dimensFile.exists()) {
            document("res/values/dimens.xml").use { doc ->
                val dimens = doc.getElementsByTagName("dimen")
                for (i in 0 until dimens.length) {
                    val node = dimens.item(i)
                    val nameAttr = node.attributes?.getNamedItem("name")?.nodeValue ?: continue
                    when {
                        nameAttr.contains("bottom_sheet") && nameAttr.contains("radius") ->
                            node.textContent = "28dp"
                        nameAttr.contains("dialog") && nameAttr.contains("radius") ->
                            node.textContent = "28dp"
                        nameAttr.contains("card") && nameAttr.contains("radius") ->
                            node.textContent = "20dp"
                        nameAttr.contains("button") && nameAttr.contains("radius") ->
                            node.textContent = "24dp"
                    }
                }
            }
        }

        // Update static XML accent/surface fallbacks for views inflated before Monet overrides apply
        listOf("res/values/colors.xml", "res/values-night/colors.xml").forEach { path ->
            val file = get(path)
            if (file.exists()) {
                val isNight = path.contains("night")
                document(path).use { doc ->
                    val colors = doc.getElementsByTagName("color")
                    for (i in 0 until colors.length) {
                        val node = colors.item(i)
                        val value = node.textContent?.trim()?.uppercase() ?: continue
                        when (value) {
                            "#FE2C55", "#FFFE2C55", "#FF2C55", "#FFFF2C55" ->
                                node.textContent = if (isNight) "#D0BCFF" else "#6750A4"
                            "#121212", "#FF121212", "#161823", "#FF161823" ->
                                if (isNight) node.textContent = "#141218"
                        }
                    }
                }
            }
        }
    }
}

@Suppress("unused")
val material3ExpressivePatch = bytecodePatch(
    name = "Material 3 Expressive UI",
    description = "App-wide Material 3 Expressive theme: Monet tonal surfaces across search/profile/inbox, " +
        "wavy M3E loading indicators, expressive rounded sheets/cards, floating pill bottom bar, and spring press physics.",
) {
    compatibleWith(*AppCompatibilities.tiktok())

    // Wire Hushfeed's settingsPatch here if you want an in-app toggle row:
    // dependsOn(settingsPatch, material3ExpressiveResourcePatch)
    dependsOn(material3ExpressiveResourcePatch)

    val floatingNavBar by booleanOption(
        key = "m3e_floating_nav",
        default = true,
        title = "Floating pill bottom bar",
        description = "Detaches the bottom navigation bar into a floating M3E pill container.",
    )

    val springMotion by booleanOption(
        key = "m3e_spring_motion",
        default = true,
        title = "Expressive spring touch motion",
        description = "Adds spring-based press/release morphing to buttons, chips, and tabs.",
    )

    val tonalSurfaces by booleanOption(
        key = "m3e_tonal_surfaces",
        default = true,
        title = "App-wide Monet tonal surfaces",
        description = "Themes search, profile, inbox, sheets, cards, switches, and inputs with Android 12+ Material You tones.",
    )

    val wavyLoaders by booleanOption(
        key = "m3e_wavy_loaders",
        default = true,
        title = "M3E wavy loading indicators",
        description = "Replaces search, feed, and page spinners with animated Material 3 Expressive wavy loaders.",
    )

    val sheetCornerRadiusDp by intOption(
        key = "m3e_sheet_radius_dp",
        default = 28,
        title = "Sheet & dialog corner radius (dp)",
        description = "Corner radius applied to bottom sheets, comments, and dialogs.",
    )

    execute {
        val floatingFlag = if (floatingNavBar == true) 1 else 0
        val springFlag = if (springMotion == true) 1 else 0
        val tonalFlag = if (tonalSurfaces == true) 1 else 0
        val wavyFlag = if (wavyLoaders == true) 1 else 0
        val radiusDp = sheetCornerRadiusDp ?: 28

        val appOnCreate = applicationOnCreateFingerprint.method
        appOnCreate.addInstruction(
            appOnCreate.implementation!!.instructions.size - 1,
            """
                const/4 v0, 0x$floatingFlag
                const/4 v1, 0x$springFlag
                const/4 v2, 0x$tonalFlag
                const/4 v3, 0x$wavyFlag
                const/16 v4, $radiusDp
                invoke-static {p0, v0, v1, v2, v3, v4}, $EXTENSION_CLASS_DESCRIPTOR->install(Landroid/app/Application;ZZZZI)V
            """.trimIndent(),
        )
    }
}
