package com.today.reminders

import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object WidgetAppearance {
    val themes = listOf("Linen", "Sage", "Dark", "Transparent")
    fun apply(context: Context, views: RemoteViews) {
        val prefs = context.getSharedPreferences("today_appearance", 0)
        val theme = prefs.getString("theme", "Linen")
        val opacity = prefs.getInt("opacity", 90).coerceIn(0,100)
        val background = when(theme) {
            "Sage" -> Color.rgb(211,224,207)
            "Dark" -> Color.rgb(34,46,39)
            else -> Color.rgb(245,243,233)
        }
        val lightText = theme == "Dark" || (theme == "Transparent" && prefs.getBoolean("lightText", true))
        val ink = Color.parseColor(if(lightText) "#F8F7EF" else "#344237")
        val accent = Color.parseColor(if(lightText) "#DCE9D6" else "#526C5B")
        val alpha = if(theme == "Transparent") 0 else opacity * 255 / 100
        views.setImageViewResource(R.id.widget_panel_image, R.drawable.shared_widget_panel)
        views.setInt(R.id.widget_panel_image, "setColorFilter", background)
        views.setInt(R.id.widget_panel_image, "setImageAlpha", alpha)
        views.setInt(R.id.widget_root, "setBackgroundColor", Color.TRANSPARENT)
        views.setInt(R.id.widget_sunrise, "setColorFilter", accent)
        views.setTextColor(R.id.widget_heading, accent)
        views.setTextColor(R.id.widget_body, ink)
        views.setTextColor(R.id.widget_footer, accent)
        views.setInt(R.id.widget_rule, "setBackgroundColor", accent)
    }
}

@Composable
fun WidgetAppearanceDialog(close: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("today_appearance",0) }
    var theme by remember { mutableStateOf(prefs.getString("theme","Linen") ?: "Linen") }
    var opacity by remember { mutableStateOf(prefs.getInt("opacity",90).toFloat()) }
    var interactive by remember { mutableStateOf(prefs.getBoolean("interactive", true)) }
    var lightText by remember { mutableStateOf(prefs.getBoolean("lightText",true)) }
    AlertDialog(onDismissRequest=close, title={Text("Lock screen appearance")}, text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            WidgetAppearance.themes.forEach { option ->
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected=theme==option,onClick={theme=option})
                    Text(option)
                }
            }
            if(theme!="Transparent") {
                Text("Background opacity: ${opacity.toInt()}%")
                Slider(value=opacity,onValueChange={opacity=it},valueRange=20f..100f)
            } else {
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    Switch(checked=lightText,onCheckedChange={lightText=it})
                    Spacer(Modifier.width(8.dp))
                    Text("Light text")
                }
            }
            if (!SharedBoardCache(context).isDashboard()) Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) { Switch(checked=interactive,onCheckedChange={interactive=it}); Spacer(Modifier.width(8.dp)); Text("Interactive reminders") }
            Text("Choose a contrast that stays readable over your wallpaper.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick={
        prefs.edit().putString("theme",theme).putInt("opacity",opacity.toInt()).putBoolean("lightText",lightText).putBoolean("interactive",interactive).apply()
        TodayWidget.refresh(context)
        close()
    }){Text("Apply")}},dismissButton={TextButton(onClick=close){Text("Cancel")}})
}
