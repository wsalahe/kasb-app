package us.ci.kasb.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.Screen
import us.ci.kasb.app.content.Content
import us.ci.kasb.app.ui.GhostButton
import us.ci.kasb.app.ui.Kasb
import us.ci.kasb.app.ui.KasbScaffold
import us.ci.kasb.app.ui.KasbField
import us.ci.kasb.app.ui.PrimaryButton
import us.ci.kasb.app.ui.ErrorNote
import us.ci.kasb.app.ui.NoticeNote
import us.ci.kasb.app.ui.errorFor
import us.ci.kasb.app.ui.LocalStr
import us.ci.kasb.app.ui.Panel

// Learn and FAQ read the site's own words, embedded in Content.kt so the app shows the same
// copy as kasb.us.ci without loading a webview.

@Composable
fun LearnScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    KasbScaffold(title = s.learn, onBack = { vm.back() }) {
        Spacer(Modifier.height(6.dp))
        Content.articles.forEach { article ->
            Panel(
                Modifier
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickableCard { vm.go(Screen.Article(article.slug)) },
            ) {
                Text(
                    if (arabic) article.titleAr else article.titleEn,
                    style = MaterialTheme.typography.titleMedium,
                    color = Kasb.Text,
                )
                Spacer(Modifier.height(6.dp))
                val body = if (arabic) article.bodyAr else article.bodyEn
                val preview = body.split("\n").firstOrNull { it.length > 60 } ?: body.take(160)
                Text(
                    preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = Kasb.Muted,
                    maxLines = 3,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Text(s.readArticle, style = MaterialTheme.typography.bodySmall, color = Kasb.Text, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ArticleScreen(vm: AppViewModel, slug: String) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    val article = Content.articles.firstOrNull { it.slug == slug }
    KasbScaffold(title = if (article == null) s.learn else (if (arabic) article.titleAr else article.titleEn), onBack = { vm.back() }) {
        Spacer(Modifier.height(6.dp))
        if (article == null) {
            Panel { Text(s.errGeneric, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted) }
            return@KasbScaffold
        }
        val body = if (arabic) article.bodyAr else article.bodyEn
        body.split("\n").forEach { line ->
            if (line.isNotBlank()) {
                val isHeading = line.length < 70 && !line.startsWith("- ")
                Text(
                    line,
                    style = if (isHeading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    color = if (isHeading) Kasb.Text else Kasb.Muted,
                    modifier = Modifier.padding(bottom = if (isHeading) 6.dp else 12.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton(s.backToLearn, { vm.back() })
    }
}

@Composable
fun FaqScreen(vm: AppViewModel) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    KasbScaffold(title = s.faq, onBack = { vm.back() }) {
        Spacer(Modifier.height(6.dp))
        Content.faq.forEach { item ->
            val question = if (arabic) item.questionAr.ifBlank { item.questionEn } else item.questionEn
            val answer = if (arabic) item.answerAr.ifBlank { item.answerEn } else item.answerEn
            Panel(Modifier.padding(bottom = 10.dp)) {
                Text(question, style = MaterialTheme.typography.titleMedium, color = Kasb.Text)
                Spacer(Modifier.height(6.dp))
                Text(answer, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
            }
        }
    }
}

@Composable
fun LegalScreen(vm: AppViewModel, kind: String) {
    val s = LocalStr.current
    val arabic = vm.lang.arabic
    val title = if (kind == "privacy") s.privacy else s.terms
    val english = if (kind == "privacy") Content.privacyEn else Content.termsEn
    val translated = if (kind == "privacy") Content.privacyAr else Content.termsAr
    val body = if (arabic && translated.isNotBlank()) translated else english
    KasbScaffold(title = title, onBack = { vm.back() }) {
        Spacer(Modifier.height(6.dp))
        if (arabic && translated.isBlank()) {
            Panel(Modifier.padding(bottom = 12.dp)) {
                Text(s.legalEnglishOnly, style = MaterialTheme.typography.bodySmall, color = Kasb.Muted)
            }
        }
        Panel {
            body.split("\n").forEach { line ->
                if (line.isNotBlank()) {
                    Text(
                        line,
                        style = if (arabic && translated.isNotBlank()) MaterialTheme.typography.bodyLarge
                            else MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        textAlign = if (arabic && translated.isNotBlank()) TextAlign.Right else TextAlign.Left,
                        color = Kasb.Muted,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                }
            }
        }
    }
}

private fun Modifier.clickableCard(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Composable
fun ForgotScreen(vm: AppViewModel) {
    val s = LocalStr.current
    var email by rememberSaveable { mutableStateOf("") }
    KasbScaffold(title = s.resetTitle, onBack = { vm.go(Screen.Login) }) {
        Text(s.resetInstructions, style = MaterialTheme.typography.bodyMedium, color = Kasb.Muted)
        Spacer(Modifier.height(16.dp))
        if (vm.error != null) {
            ErrorNote(s.errorFor(vm.error))
            Spacer(Modifier.height(12.dp))
        }
        if (vm.notice == "reset_requested") {
            NoticeNote(s.resetRequested)
            Spacer(Modifier.height(12.dp))
        }
        KasbField(s.email, email, { email = it }, keyboard = KeyboardType.Email)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(s.sendResetLink, { vm.requestPasswordReset(email) }, enabled = email.isNotBlank(), busy = vm.busy)
    }
}
