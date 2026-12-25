/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 */
package app.morphe.patches.tiktok.misc.theme

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.AccessFlags
import app.morphe.patches.shared.compat.AppCompatibilities

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lapp/morphe/extension/tiktok/theme/Material3ExpressiveHook;"

internal val mainActivityOnCreateFingerprint = fingerprint {
    accessFlags(AccessFlags.PUBLIC)
    returns("V")
    parameters("Landroid/os/Bundle;")
    custom { method, classDef ->
        method.name == "onCreate" &&
            (classDef.type.endsWith("/MainActivity;") ||
                classDef.type.endsWith("/SplashActivity;"))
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
    dependsOn(material3ExpressiveResourcePatch)

    execute {
        val onCreate = mainActivityOnCreateFingerprint.method
        val insertAt = (onCreate.implementation!!.instructions.size - 1).coerceAtLeast(0)
        onCreate.addInstruction(
            insertAt,
            "invoke-static {p0}, $EXTENSION_CLASS_DESCRIPTOR->installFromActivity(Landroid/app/Activity;)V",
        )
    }
}
