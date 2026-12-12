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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import us.ci.kasb.app.AppViewModel
import us.ci.kasb.app.Screen
import us.ci.kasb.app.content.Content
import us.ci.kasb.app.ui.AdBanner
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
        vm.config.bannerFor("learn", "end_of_content")?.let { slot -> AdBanner(slot) }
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
        var paragraphs = 0
        body.split("\n").forEach { line ->
            if (line.isNotBlank()) {
                val isHeading = line.length < 70 && !line.startsWith("- ")
                Text(
                    line,
                    style = if (isHeading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    color = if (isHeading) Kasb.Text else Kasb.Muted,
                    modifier = Modifier.padding(bottom = if (isHeading) 6.dp else 12.dp),
                )
                paragraphs += 1
                if (paragraphs == 3) {
                    vm.config.bannerFor("article", "after_paragraph_3")?.let { slot -> AdBanner(slot) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        vm.config.bannerFor("article", "end_of_content")?.let { slot -> AdBanner(slot) }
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
        vm.config.bannerFor("faq", "end_of_content")?.let { slot -> AdBanner(slot) }
    }
}

@Composable
fun LegalScreen(vm: AppViewModel, kind: String) {
    val strings = LocalStr.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val arabic = vm.lang.arabic
    val privacy = kind == "privacy"
    val resource = when {
        privacy && arabic -> us.ci.kasb.app.R.raw.privacy_ar
        privacy -> us.ci.kasb.app.R.raw.privacy_en
        arabic -> us.ci.kasb.app.R.raw.terms_ar
        else -> us.ci.kasb.app.R.raw.terms_en
    }
    val paragraphs = remember(resource) {
        context.resources.openRawResource(resource).bufferedReader().use { reader ->
            val json = org.json.JSONArray(reader.readText())
            List(json.length()) { index ->
                val item = json.getJSONObject(index)
                item.getBoolean("heading") to item.getString("text")
            }
        }
    }
    KasbScaffold(title = if (privacy) strings.privacy else strings.terms, onBack = { vm.back() }) {
        Spacer(Modifier.height(8.dp))
        Panel {
            paragraphs.forEach { (heading, text) ->
                Text(text, style = if (heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                    color = if (heading) Kasb.Text else Kasb.Muted,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        GhostButton(if (arabic) "افتح النسخة على الموقع" else "Open the current version on the website", {
            val language = if (arabic) "/ar" else ""
            val document = if (privacy) "privacy" else "terms"
            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://kasb.us.ci$language/$document"))) }
        })
        vm.config.bannerFor(if (privacy) "privacy" else "terms", "end_of_content")?.let { slot -> AdBanner(slot) }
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
