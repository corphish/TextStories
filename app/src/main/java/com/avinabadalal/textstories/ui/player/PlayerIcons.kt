package com.avinabadalal.textstories.ui.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/** The pause icon: two vertical bars. The core icon set has no pause icon, and the extended set is large. */
val Icons.Filled.PauseBars: ImageVector
    get() = pauseBars ?: materialIcon(name = "Filled.PauseBars") {
        materialPath {
            moveTo(6f, 19f)
            horizontalLineToRelative(4f)
            verticalLineTo(5f)
            horizontalLineTo(6f)
            verticalLineToRelative(14f)
            close()
            moveTo(14f, 5f)
            verticalLineToRelative(14f)
            horizontalLineToRelative(4f)
            verticalLineTo(5f)
            horizontalLineToRelative(-4f)
            close()
        }
    }.also { pauseBars = it }

private var pauseBars: ImageVector? = null
