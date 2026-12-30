package io.github.caiyunweather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

val Faded = Color.White.copy(alpha = 0.75f)

/** Background that follows the weather; all colours are dark enough for white text. */
fun skyBrush(skycon: String?, dark: Boolean): Brush {
    val code = skycon.orEmpty()
    val (top, bottom) = when {
        "RAIN" in code -> Color(0xFF243B55) to Color(0xFF4B6681)
        "SNOW" in code -> Color(0xFF415A72) to Color(0xFF6D869D)
        "HAZE" in code || code == "DUST" || code == "SAND" -> Color(0xFF574B3F) to Color(0xFF857460)
        code == "CLOUDY" || code == "FOG" -> Color(0xFF3F5266) to Color(0xFF687D92)
        code.endsWith("NIGHT") -> Color(0xFF0B1437) to Color(0xFF2E3F70)
        else -> Color(0xFF12579F) to Color(0xFF3B80C2)
    }
    val shade = if (dark) 0.4f else 0f
    return Brush.verticalGradient(listOf(lerp(top, Color.Black, shade), lerp(bottom, Color.Black, shade)))
}

@Composable
fun Glass(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.14f)).padding(16.dp)
    ) {
        if (title != null) {
            Text(title, color = Faded, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

@Composable
fun Field(name: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(name, Modifier.weight(2f), color = Faded)
        Text(value, Modifier.weight(3f))
    }
}
