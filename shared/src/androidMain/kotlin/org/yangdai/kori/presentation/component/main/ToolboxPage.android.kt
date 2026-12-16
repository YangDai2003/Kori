package org.yangdai.kori.presentation.component.main

import android.os.Build
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowRight
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kfile.PlatformFile
import kori.shared.generated.resources.Res
import kori.shared.generated.resources.home_widget
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource


@Composable
actual fun WidgetListItem() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { GlanceAppWidgetManager(context.applicationContext) }
    // Receiver 位于 androidApp 模块，通过反射按类名获取，避免共享库反向依赖应用模块
    @Suppress("UNCHECKED_CAST")
    val receiverClass = remember {
        Class.forName("org.yangdai.kori.presentation.glance.MyAppWidgetReceiver")
            .asSubclass(GlanceAppWidgetReceiver::class.java) as Class<out GlanceAppWidgetReceiver>
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            manager.setWidgetPreviews(receiverClass.kotlin)
        }
    }
    ListItem(
        modifier = Modifier
            .padding(bottom = 8.dp)
            .clip(CardDefaults.shape),
        onClick = {
            scope.launch {
                manager.requestPinGlanceAppWidget(receiverClass)
            }
        },
        colors = ListItemDefaults.colors(containerColor = CardDefaults.elevatedCardColors().containerColor),
        content = { Text(stringResource(Res.string.home_widget)) },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowRight,
                contentDescription = null
            )
        }
    )
}

@Composable
actual fun DropTarget(onFilePicked: (PlatformFile) -> Unit) {
}