package org.ea2oy.omnishack.modes.api

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.ea2oy.omnishack.core.model.ModeId

/**
 * Stateless Compose UI renderer for a mode plugin, decoupled from the headless ForegroundService driver.
 */
interface ModeScreenRenderer<TState> {
    val modeId: ModeId

    @Composable
    fun Content(
        state: TState,
        widthSizeClass: WindowWidthSizeClass,
        onCommand: (ModeCommand) -> Unit,
        modifier: Modifier
    )

    fun onWaterfallTap(audioFreqHz: Float, isLongPress: Boolean, onCommand: (ModeCommand) -> Unit)
}
