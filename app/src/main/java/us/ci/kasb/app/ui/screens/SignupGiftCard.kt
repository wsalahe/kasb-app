package us.ci.kasb.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.PrimaryButton

// The welcome gift, in one card. It takes the two numbers as parameters and holds none of its own:
// the site decides the bonus, and a build never carries a figure. If the signup response came back
// without a bonus there is no card to show at all.
data class SignupGift(val points: String, val dollars: String, val title: String)

@Composable
fun SignupGiftDialog(gift: SignupGift, onClose: () -> Unit) {
    val s = LocalStr.current
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF128A6E), Color(0xFF065F46))))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x33FFFFFF))
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    gift.dollars,
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                gift.title.ifBlank { s.signupGiftTitle },
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                s.signupGiftBody
                    .replace("{points}", gift.points)
                    .replace("{dollars}", gift.dollars),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xE6FFFFFF),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(s.signupGiftClose, onClose)
        }
    }
}
