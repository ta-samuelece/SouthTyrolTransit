@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package org.southtyrol.transit.design

import android.os.Build
import android.view.ViewParent
import android.view.Window
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.isCrossWindowBlurEnabled
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.PopupProperties

/**
 * Shared visual tokens for frosted-glass flyout surfaces and subtle backdrop blurs.
 */
object FlyoutBlur {
    val BackdropRadius = 12.dp
    val SurfaceBlurRadius = 28.dp
    const val SurfaceAlpha = 0.86f
    const val ScrimAlpha = 0.16f
    const val PopupScrimAlpha = 0.10f
    const val BorderAlpha = 0.40f

    /**
     * Opacity of the surface-container roles inside a frosted flyout, so cards, grouped rows and pills
     * on the sheet let the blur through as well instead of sitting on it as solid blocks.
     */
    const val InnerSurfaceAlpha = 0.50f
}

/** [scheme] with its surface-container roles made translucent for use inside a frosted flyout. */
fun flyoutInnerColorScheme(scheme: ColorScheme): ColorScheme = scheme.copy(
    surfaceContainerLowest = scheme.surfaceContainerLowest.copy(alpha = FlyoutBlur.InnerSurfaceAlpha),
    surfaceContainerLow = scheme.surfaceContainerLow.copy(alpha = FlyoutBlur.InnerSurfaceAlpha),
    surfaceContainer = scheme.surfaceContainer.copy(alpha = FlyoutBlur.InnerSurfaceAlpha),
    surfaceContainerHigh = scheme.surfaceContainerHigh.copy(alpha = FlyoutBlur.InnerSurfaceAlpha),
    surfaceContainerHighest = scheme.surfaceContainerHighest.copy(alpha = FlyoutBlur.InnerSurfaceAlpha),
)

/**
 * Content of a frosted flyout: while [blurred], the surface-container roles are translucent, so every
 * inner card and grouped row built from them shares the flyout's blur. Unchanged when blur is off.
 * [TransitModalBottomSheet] applies it itself; dialogs wrap their content in it.
 */
@Composable
fun FlyoutSurfaces(blurred: Boolean = isFlyoutBlurEnabled(), content: @Composable () -> Unit) {
    if (!blurred) return content()
    MaterialTheme(
        colorScheme = flyoutInnerColorScheme(MaterialTheme.colorScheme),
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
        content = content,
    )
}

/**
 * Whether cross-window/flyout blur is active on this device right now (API 31+ with system blur
 * enabled; automatically false on Battery Saver, Reduce Blur Effects, or unsupported GPUs).
 */
@Composable
fun isFlyoutBlurEnabled(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LocalWindowInfo.current.isCrossWindowBlurEnabled

/** Returns a frosted translucent tint of [opaque] when [blurred] is true, or [opaque] unchanged. */
fun flyoutContainerColor(opaque: Color, blurred: Boolean): Color =
    if (blurred) opaque.copy(alpha = FlyoutBlur.SurfaceAlpha) else opaque

@Composable
fun flyoutContainerColor(opaque: Color): Color =
    flyoutContainerColor(opaque, isFlyoutBlurEnabled())

@Composable
fun flyoutBorder(blurred: Boolean = isFlyoutBlurEnabled()): BorderStroke? =
    if (blurred) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = FlyoutBlur.BorderAlpha)) else null

/**
 * [DialogProperties] configured for frosted-glass surface blur + subtle backdrop blur when
 * [blurred] is true, falling back to standard opaque dialog properties when disabled.
 */
fun flyoutDialogProperties(
    windowShape: Shape,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    usePlatformDefaultWidth: Boolean = true,
    decorFitsSystemWindows: Boolean = true,
    blurred: Boolean,
): DialogProperties = DialogProperties(
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
    usePlatformDefaultWidth = usePlatformDefaultWidth,
    decorFitsSystemWindows = decorFitsSystemWindows,
    blurBehindRadius = if (blurred) FlyoutBlur.BackdropRadius else 0.dp,
    backgroundBlurRadius = if (blurred) FlyoutBlur.SurfaceBlurRadius else 0.dp,
    scrimAlpha = if (blurred) FlyoutBlur.ScrimAlpha else Float.NaN,
    windowShape = if (blurred) windowShape else null,
)

@Composable
fun flyoutDialogProperties(
    windowShape: Shape,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    usePlatformDefaultWidth: Boolean = true,
    decorFitsSystemWindows: Boolean = true,
): DialogProperties = flyoutDialogProperties(
    windowShape = windowShape,
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
    usePlatformDefaultWidth = usePlatformDefaultWidth,
    decorFitsSystemWindows = decorFitsSystemWindows,
    blurred = isFlyoutBlurEnabled(),
)

/**
 * [PopupProperties] configured for subtle backdrop blur and light scrim when [blurred] is true,
 * falling back to standard popup properties when disabled.
 */
fun flyoutPopupProperties(
    focusable: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    clippingEnabled: Boolean = true,
    blurred: Boolean,
): PopupProperties = PopupProperties(
    focusable = focusable,
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
    clippingEnabled = clippingEnabled,
    blurBehindRadius = if (blurred) FlyoutBlur.BackdropRadius else 0.dp,
    scrimAlpha = if (blurred) FlyoutBlur.PopupScrimAlpha else Float.NaN,
)

@Composable
fun flyoutPopupProperties(
    focusable: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    clippingEnabled: Boolean = true,
): PopupProperties = flyoutPopupProperties(
    focusable = focusable,
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
    clippingEnabled = clippingEnabled,
    blurred = isFlyoutBlurEnabled(),
)

/**
 * Animates a subtle blur over the underlying content while an in-layout flyout is [active],
 * avoiding any graphics layer allocation while inactive.
 */
@Composable
fun Modifier.flyoutBackdropBlur(active: Boolean): Modifier {
    val enabled = isFlyoutBlurEnabled()
    val reduced = LocalReducedMotion.current
    val radius by animateDpAsState(
        targetValue = if (active && enabled) FlyoutBlur.BackdropRadius else 0.dp,
        animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "flyoutBackdropBlur",
    )
    return if (radius > 0.dp) blur(radius, edgeTreatment = BlurredEdgeTreatment.Rectangle) else this
}

/**
 * Animated scrim color for in-layout flyout backdrops when cross-window blur is enabled.
 */
@Composable
fun flyoutOverlayScrimColor(active: Boolean): Color {
    val enabled = isFlyoutBlurEnabled()
    val reduced = LocalReducedMotion.current
    val alpha by animateFloatAsState(
        targetValue = if (active && enabled) FlyoutBlur.PopupScrimAlpha else 0f,
        animationSpec = if (reduced) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "flyoutOverlayScrim",
    )
    return MaterialTheme.colorScheme.scrim.copy(alpha = alpha)
}

/**
 * App-wide [ModalBottomSheet] wrapper applying frosted translucency, lighter scrim, and native
 * window blur-behind when system cross-window blur is enabled.
 */
@Composable
fun TransitModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetGesturesEnabled: Boolean = true,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val blurred = isFlyoutBlurEnabled()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetGesturesEnabled,
        shape = shape,
        containerColor = flyoutContainerColor(containerColor, blurred),
        contentColor = contentColor,
        scrimColor = if (blurred) scrimColor.copy(alpha = FlyoutBlur.ScrimAlpha) else scrimColor,
        dragHandle = dragHandle,
        properties = properties,
    ) {
        ApplyDialogWindowBlur(enabled = blurred, radius = FlyoutBlur.BackdropRadius)
        // The sheet's own column scope, so content keeps its weights and alignment.
        val sheet = this
        FlyoutSurfaces(blurred) { sheet.content() }
    }
}

@Composable
private fun ApplyDialogWindowBlur(enabled: Boolean, radius: Dp) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    val radiusPx = with(LocalDensity.current) { radius.roundToPx() }
    DisposableEffect(view, enabled, radiusPx) {
        val window = findDialogWindow(view.parent)
        if (window != null) {
            WindowBlurApi31Impl.setBlurBehind(window, if (enabled) radiusPx else 0)
        }
        onDispose {
            if (window != null) {
                WindowBlurApi31Impl.setBlurBehind(window, 0)
            }
        }
    }
}

private tailrec fun findDialogWindow(parent: ViewParent?): Window? = when {
    parent is DialogWindowProvider -> parent.window
    parent != null -> findDialogWindow(parent.parent)
    else -> null
}

@RequiresApi(Build.VERSION_CODES.S)
private object WindowBlurApi31Impl {
    fun setBlurBehind(window: Window, radiusPx: Int) {
        val attrs = window.attributes
        if (radiusPx > 0) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            attrs.blurBehindRadius = radiusPx
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            attrs.blurBehindRadius = 0
        }
        window.attributes = attrs
    }
}
