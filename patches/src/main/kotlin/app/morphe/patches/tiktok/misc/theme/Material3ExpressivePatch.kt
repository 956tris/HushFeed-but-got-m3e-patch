/*
 * Copyright (C) 2026
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * Liquid Glass + Material 3 Expressive (M3E) theme ported from SkyTok
 * (https://git.skytok.site/skytok/SkyTok, © 2025-2026 @nebeesny) into HushFeed.
 */
package app.morphe.patches.tiktok.misc.theme

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.decode
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.packageMetadata
import app.morphe.patcher.patch.resourceFile
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patches.shared.compat.AppCompatibilities
import app.morphe.patches.tiktok.interaction.videooverlays.COMMENT_PAGE_BASE
import app.morphe.patches.tiktok.interaction.videooverlays.PROFILE_PAGE_MENU
import app.morphe.patches.tiktok.interaction.videooverlays.SIDEBAR_MENU_PAGE
import app.morphe.patches.tiktok.interaction.videooverlays.TUX_BASE_SHEET
import app.morphe.patches.tiktok.interaction.videooverlays.isSheetStart
import app.morphe.patches.tiktok.interaction.videooverlays.isViewCreated
import app.morphe.patches.tiktok.interaction.videooverlays.tuxSheetDialogIndex
import app.morphe.patches.tiktok.misc.extension.MainActivityOnCreateFingerprint
import app.morphe.patches.tiktok.misc.extension.sharedExtensionPatch
import app.morphe.util.addInstruction
import app.morphe.util.addInstructionsAtControlFlowLabel
import app.morphe.util.findMutableMethodOf
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import org.w3c.dom.Element

private const val EXTENSION_CLASS =
    "Lapp/morphe/extension/tiktok/theme/Material3ExpressiveHook;"

private const val M3E_DARK_SURFACE = "#141218"
private const val M3E_LIGHT_PRIMARY = "#6750A4"
private const val M3E_DARK_PRIMARY = "#D0BCFF"

private val material3ExpressiveResourcePatch = resourcePatch(
    description = "Applies verified TikTok 48.3.3 Material 3 Expressive tonal colors, " +
        "accent tokens, dark surface tokens, and expressive corner radii to XML resources.",
) {
    execute {
        val versionName = packageMetadata.versionName

        // 1. Decode only the verified resource XMLs we touch.
        decode("res/values*/colors.xml", "res/values*/styles.xml")

        val resDir = resourceFile("res")
        val valueDirs = resDir.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("values") }

        // 2. Rewrite verified 48.3.3 dark background grays to M3E tonal surface (#141218).
        val darkBackgrounds = versionName?.let { DARK_BACKGROUND_COLORS[it] }.orEmpty()
        if (darkBackgrounds.isNotEmpty()) {
            valueDirs.map { it.resolve("colors.xml") }.filter { it.isFile }.forEach { file ->
                val rel = file.relativeTo(resDir.parentFile).invariantSeparatorsPath
                document(rel).use { doc ->
                    val colors = doc.getElementsByTagName("color")
                    for (i in 0 until colors.length) {
                        val el = colors.item(i) as? Element ?: continue
                        val name = el.getAttribute("name")
                        if (name in darkBackgrounds) {
                            el.textContent = M3E_DARK_SURFACE
                        }
                    }
                }
            }
        }

        // 3. Rewrite verified 48.3.3 dark surface style literals & accent tokens.
        val surfaceItems = versionName?.let { SURFACE_STYLE_ITEMS[it] }.orEmpty()
        val raisedItems = versionName?.let { RAISED_STYLE_ITEMS[it] }.orEmpty()
        val accentTokens = versionName?.let { ACCENT_TOKENS[it] }
            ?.values?.flatMapTo(linkedSetOf()) { listOf(it.first, it.second) }
            .orEmpty()

        valueDirs.map { it.resolve("styles.xml") }.filter { it.isFile }.forEach { file ->
            val rel = file.relativeTo(resDir.parentFile).invariantSeparatorsPath
            val isNight = file.parentFile.name.contains("night")
            document(rel).use { doc ->
                if (surfaceItems.isNotEmpty()) {
                    rewriteDarkStyleItems(doc, surfaceItems, M3E_DARK_SURFACE, raisedItems)
                }
                if (accentTokens.isNotEmpty()) {
                    val targetPrimary = if (isNight) M3E_DARK_PRIMARY else M3E_LIGHT_PRIMARY
                    recolorAccentItems(doc, accentTokens, targetPrimary)
                }
            }
        }
    }
}

@Suppress("unused")
val material3ExpressivePatch = bytecodePatch(
    name = "Material 3 Expressive UI",
    description = "SkyTok-inspired Liquid Glass + Material 3 Expressive theme for TikTok 48.3.3: " +
        "real hardware-accelerated glass blur and specular rims on floating nav bar, sheets, " +
        "comments, and search; Monet dynamic tonal roles; wavy M3E loading indicators; " +
        "and spring press motion.",
) {
    compatibleWith(*AppCompatibilities.tiktok())
    dependsOn(sharedExtensionPatch, material3ExpressiveResourcePatch)

    execute {
        // 1. Verified MainActivity.onCreate entry point (single-arg call).
        val onCreate = MainActivityOnCreateFingerprint.method
        val insertAt = (onCreate.implementation!!.instructions.size - 1).coerceAtLeast(0)
        onCreate.addInstruction(
            insertAt,
            "invoke-static {p0}, $EXTENSION_CLASS->installFromActivity(Landroid/app/Activity;)V",
        )

        // 2. Verified TUX BaseSheet.onStart -> real Liquid Glass blur + 28dp sheet chrome.
        classDefByOrNull(TUX_BASE_SHEET)?.let { sheetClass ->
            val onStart = sheetClass.methods.firstOrNull(::isSheetStart)
            if (onStart != null) {
                val at = tuxSheetDialogIndex(onStart)
                if (at >= 0) {
                    val mutable = mutableClassDefBy(TUX_BASE_SHEET).findMutableMethodOf(onStart)
                    val dialogReg =
                        (mutable.implementation!!.instructions.elementAt(at) as OneRegisterInstruction).registerA
                    mutable.addInstruction(
                        at + 1,
                        "invoke-static/range { v$dialogReg .. v$dialogReg }, " +
                            "$EXTENSION_CLASS->onTuxSheetShown(Landroid/app/Dialog;)V",
                    )
                }
            }
        }

        // 3. Verified comment sheet container (BaseCommentPageContainerFragment.onViewCreated).
        classDefByOrNull(COMMENT_PAGE_BASE)?.let { commentClass ->
            val onViewCreated = commentClass.methods.firstOrNull(::isViewCreated)
            if (onViewCreated != null) {
                val mutable = mutableClassDefBy(COMMENT_PAGE_BASE).findMutableMethodOf(onViewCreated)
                val returns = mutable.implementation!!.instructions.withIndex()
                    .filter { it.value.opcode == Opcode.RETURN_VOID }
                    .map { it.index }
                returns.reversed().forEach { index ->
                    mutable.addInstructionsAtControlFlowLabel(
                        index,
                        "invoke-static/range { p1 .. p1 }, " +
                            "$EXTENSION_CLASS->onCommentSheetCreated(Landroid/view/View;)V",
                    )
                }
            }
        }

        // 4. Verified profile sidebar & menu pages.
        listOf(SIDEBAR_MENU_PAGE, PROFILE_PAGE_MENU).forEach { menuDescriptor ->
            classDefByOrNull(menuDescriptor)?.let { menuClass ->
                val onViewCreated = menuClass.methods.firstOrNull(::isViewCreated)
                if (onViewCreated != null) {
                    val mutable = mutableClassDefBy(menuDescriptor).findMutableMethodOf(onViewCreated)
                    val returns = mutable.implementation!!.instructions.withIndex()
                        .filter { it.value.opcode == Opcode.RETURN_VOID }
                        .map { it.index }
                    returns.reversed().forEach { index ->
                        mutable.addInstructionsAtControlFlowLabel(
                            index,
                            "invoke-static/range { p1 .. p1 }, " +
                                "$EXTENSION_CLASS->onMenuPageCreated(Landroid/view/View;)V",
                        )
                    }
                }
            }
        }

        // 5. Verified detail "Add comment..." bottom bar (DetailBottomFakeInput).
        runCatching {
            val rowField = DetailBottomBarFingerprint.originalMethod.detailBarRowField()
            if (rowField != null) {
                val mutable = DetailBottomBarFingerprint.method
                val returns = mutable.implementation!!.instructions.withIndex()
                    .filter { it.value.opcode == Opcode.RETURN_VOID }
                    .map { it.index }
                returns.reversed().forEach { index ->
                    mutable.addInstructionsAtControlFlowLabel(
                        index,
                        """
                            move-object/from16 v0, p0
                            iget-object v0, v0, ${rowField.definingClass}->${rowField.name}:${rowField.type}
                            invoke-static { v0 }, $EXTENSION_CLASS->onDetailInputBar(Landroid/view/View;)V
                        """,
                    )
                }
            }
        }

        // 6. Replace TikTok's base loading spinner onDraw(Canvas) directly in bytecode so the
        //    dual balls never draw on top of SkyTok's 7-shape M3E morph loader.
        val loaderCandidates = listOf(
            "Lcom/bytedance/tux/status/loading/TuxDualBallView;",
            "Lcom/bytedance/ies/dmt/ui/widget/DoubleColorBallAnimationView;",
            "Lcom/bytedance/ies/dmt/ui/widget/DmtLoadingView;",
            "Lcom/bytedance/tux/status/loading/TuxSpinner;",
            "Lcom/ss/android/ugc/aweme/base/ui/DoubleColorBallAnimationView;",
            "Lcom/ss/android/ugc/aweme/views/DoubleColorBallAnimationView;",
        )
        loaderCandidates.forEach { descriptor ->
            classDefByOrNull(descriptor)?.let { loaderClass ->
                val onDraw = loaderClass.methods.firstOrNull { method ->
                    method.name == "onDraw" &&
                        method.returnType == "V" &&
                        method.parameterTypes.map { it.toString() } == listOf("Landroid/graphics/Canvas;")
                }
                if (onDraw != null) {
                    val mutable = mutableClassDefBy(descriptor).findMutableMethodOf(onDraw)
                    mutable.addInstructionsAtControlFlowLabel(
                        0,
                        """
                            invoke-static { p0, p1 }, $EXTENSION_CLASS->drawMorphLoader(Landroid/view/View;Landroid/graphics/Canvas;)V
                            return-void
                        """,
                    )
                }
            }
        }
    }
}
