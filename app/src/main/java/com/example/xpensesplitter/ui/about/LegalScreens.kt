package com.example.xpensesplitter.ui.about

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.xpensesplitter.R
import com.example.xpensesplitter.ui.components.CardDivider
import com.example.xpensesplitter.ui.components.ListCard
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.invite.BlackBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Who holds the copyright, shown in Profile and on these screens. */
const val COPYRIGHT_HOLDER = "Giant"
const val COPYRIGHT_YEAR = "2026"

/** The privacy policy file in docs/legal, bundled as an asset. */
private const val POLICY_ASSET = "privacy-policy.md"

private suspend fun Context.readAsset(name: String): String? = withContext(Dispatchers.IO) {
    runCatching { assets.open(name).bufferedReader().use { it.readText() } }.getOrNull()
}

// ---------------------------------------------------------------- privacy policy

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val blocks by produceState<List<LegalText.Block>?>(null) {
        value = context.readAsset(POLICY_ASSET)?.let(LegalText::parse).orEmpty()
    }
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        topBar = { BlackBar(R.string.about_privacy, onBack) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        ) {
            items(blocks.orEmpty()) { b -> PolicyBlock(b) }
        }
    }
}

@Composable
private fun PolicyBlock(b: LegalText.Block) {
    val link = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold))
    when (b) {
        is LegalText.Block.Title -> Text(
            b.text,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp).semantics { heading() },
        )
        is LegalText.Block.Heading -> Text(
            b.text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 24.dp, bottom = 6.dp).semantics { heading() },
        )
        is LegalText.Block.Subheading -> Text(
            b.text,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
        )
        is LegalText.Block.Bullet -> Row(Modifier.padding(vertical = 3.dp)) {
            Text("•", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(18.dp))
            Text(b.inline.toAnnotated(link), style = MaterialTheme.typography.bodyLarge)
        }
        is LegalText.Block.Paragraph -> Text(
            b.inline.toAnnotated(link),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(vertical = 4.dp),
        )
    }
}

private fun List<LegalText.Span>.toAnnotated(link: TextLinkStyles): AnnotatedString = buildAnnotatedString {
    for (s in this@toAnnotated) when (s) {
        is LegalText.Span.Plain -> append(s.text)
        is LegalText.Span.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(s.text) }
        is LegalText.Span.Link -> withLink(LinkAnnotation.Url(s.url, link)) { append(s.text) }
    }
}

// ---------------------------------------------------------------- licences

private data class Component(val name: String, val licence: String, val asset: String? = null)

private val components = listOf(
    Component("Bricolage Grotesque (font)", "SIL Open Font License 1.1 · © 2022 The Bricolage Grotesque Project Authors", "OFL-BricolageGrotesque.txt"),
    Component("Figtree (font)", "SIL Open Font License 1.1 · © 2022 The Figtree Project Authors", "OFL-Figtree.txt"),
    Component("AndroidX, Jetpack Compose and Material 3", "Apache License 2.0 · © The Android Open Source Project"),
    Component("Navigation 3, DataStore, Lifecycle", "Apache License 2.0 · © The Android Open Source Project"),
    Component("Dagger and Hilt", "Apache License 2.0 · © The Dagger Authors"),
    Component("Kotlin, kotlinx.coroutines and kotlinx.serialization", "Apache License 2.0 · © JetBrains s.r.o. and Kotlin contributors"),
    Component("Firebase Android SDKs", "Apache License 2.0 · © Google LLC"),
    Component("ZXing (QR codes)", "Apache License 2.0 · © ZXing authors"),
    Component("Google Play services (code scanner, sign-in)", "Google APIs Terms of Service · © Google LLC"),
)

@Composable
fun LicencesScreen(onBack: () -> Unit) {
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        topBar = { BlackBar(R.string.about_licences, onBack) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)) {
            item {
                Text(
                    stringResource(R.string.about_licences_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            item {
                ListCard {
                    components.forEachIndexed { i, c ->
                        if (i > 0) CardDivider(16.dp)
                        ComponentRow(c)
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.about_copyright, COPYRIGHT_YEAR, COPYRIGHT_HOLDER),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp).navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun ComponentRow(c: Component) {
    val context = LocalContext.current
    var open by rememberSaveable(c.name) { mutableStateOf(false) }
    val text by produceState<String?>(null, open) {
        if (open && c.asset != null) value = context.readAsset(c.asset)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (c.asset != null) Modifier.clickable(role = Role.Button) { open = !open } else Modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.titleSmall)
                Text(c.licence, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (c.asset != null) {
                Icon(
                    if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = stringResource(if (open) R.string.about_hide_licence else R.string.about_show_licence),
                )
            }
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            Text(text.orEmpty(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ---------------------------------------------------------------- parsing

/** Reads the small Markdown subset the policy uses: #, ##, a bold line, "- " bullets, **bold** and [links](url). */
object LegalText {
    sealed interface Span {
        data class Plain(val text: String) : Span
        data class Bold(val text: String) : Span
        data class Link(val text: String, val url: String) : Span
    }

    sealed interface Block {
        data class Title(val text: String) : Block
        data class Heading(val text: String) : Block
        data class Subheading(val text: String) : Block
        data class Bullet(val inline: List<Span>) : Block
        data class Paragraph(val inline: List<Span>) : Block
    }

    private val inlinePattern = Regex("""\*\*(.+?)\*\*|\[(.+?)]\((https?://[^)\s]+)\)""")

    fun inline(text: String): List<Span> {
        val out = ArrayList<Span>()
        var at = 0
        for (m in inlinePattern.findAll(text)) {
            if (m.range.first > at) out += Span.Plain(text.substring(at, m.range.first))
            out += if (m.groupValues[1].isNotEmpty()) Span.Bold(m.groupValues[1]) else Span.Link(m.groupValues[2], m.groupValues[3])
            at = m.range.last + 1
        }
        if (at < text.length) out += Span.Plain(text.substring(at))
        return out
    }

    fun parse(md: String): List<Block> = md.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
        when {
            line.startsWith("## ") -> Block.Heading(line.removePrefix("## "))
            line.startsWith("# ") -> Block.Title(line.removePrefix("# "))
            line.startsWith("- ") -> Block.Bullet(inline(line.removePrefix("- ")))
            line.length > 4 && line.startsWith("**") && line.endsWith("**") && line.count { it == '*' } == 4 ->
                Block.Subheading(line.removeSurrounding("**"))
            else -> Block.Paragraph(inline(line))
        }
    }
}
