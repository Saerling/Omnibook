package com.saerling.omnibook.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Post
import com.saerling.omnibook.data.TextLink
import com.saerling.omnibook.data.Translate
import com.saerling.omnibook.data.colorFor
import com.saerling.omnibook.ui.LocalPageNav
import com.saerling.omnibook.ui.PageNav
import com.saerling.omnibook.ui.theme.Nord
import com.saerling.omnibook.ui.theme.Ty
import kotlinx.coroutines.launch

private val AUTO = Regex("""(https?://[^\s]+|www\.[^\s]+|(?<![\w@])@[\w.\-]{2,}|(?<![\w&])#[\p{L}\p{N}_]+)""")

/** Enlaces de la red más los que se reconocen en el texto (webs, @menciones, #etiquetas). */
private fun linksOf(text: String, given: List<TextLink>): List<TextLink> {
    val ok = given.filter { it.start in 0 until it.end && it.end <= text.length }.sortedBy { it.start }
    val auto = AUTO.findAll(text).mapNotNull { m ->
        var end = m.range.last + 1
        while (end > m.range.first && text[end - 1] in ".,;:!?)»”'\"") end--
        if (ok.any { it.start < end && m.range.first < it.end }) return@mapNotNull null
        val raw = text.substring(m.range.first, end)
        val target = if (raw.startsWith("www.")) "https://$raw" else raw
        TextLink(m.range.first, end, target)
    }
    return (ok + auto).sortedBy { it.start }
}

private fun annotated(text: String, links: List<TextLink>, post: Post, pages: PageNav): AnnotatedString = buildAnnotatedString {
    val style = TextLinkStyles(SpanStyle(color = Nord.Frost))
    var at = 0
    for (l in links) {
        if (l.start < at) continue
        append(text.substring(at, l.start))
        val label = text.substring(l.start, l.end)
        val t = l.target
        val ann = when {
            t.startsWith("http") -> LinkAnnotation.Url(t, style)
            t.startsWith("@") -> LinkAnnotation.Clickable(t, style) {
                val h = label.removePrefix("@")
                val did = t.removePrefix("@").takeIf { it.startsWith("did:") }
                pages.profile(Author(h, "@$h", colorFor(h), did = did), post.network)
            }
            t.startsWith("#") -> LinkAnnotation.Clickable(t, style) { pages.search(t) }
            else -> null
        }
        if (ann != null) withLink(ann) { append(label) } else append(label)
        at = l.end
    }
    if (at < text.length) append(text.substring(at))
}

/** Texto de una publicación con enlaces tocables y el botón «Traducir» cuando está en otro idioma. */
@Composable
fun PostText(post: Post, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, translatable: Boolean = true) {
    val pages = LocalPageNav.current
    val text = post.text
    var lang by remember(post.id) { mutableStateOf<String?>(null) }
    var translated by remember(post.id) { mutableStateOf<String?>(null) }
    var showing by remember(post.id) { mutableStateOf(false) }
    var busy by remember(post.id) { mutableStateOf(false) }
    var error by remember(post.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    if (translatable) LaunchedEffect(post.id) {
        lang = Translate.detect(text)?.takeIf { it != Translate.target() }
    }
    Column(modifier) {
        val shown = if (showing && translated != null) translated.orEmpty() else text
        val body = remember(shown, post.links, showing, Nord.Frost) { annotated(shown, if (showing) linksOf(shown, emptyList()) else linksOf(shown, post.links), post, pages) }
        Text(body, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        val l = lang
        if (l != null) {
            val label = when {
                busy -> "Traduciendo…"
                error != null -> error.orEmpty()
                showing -> "Traducido del ${Translate.name(l)} · Ver original"
                else -> "Traducir"
            }
            Text(
                label,
                style = Ty.meta.copy(color = Nord.Frost),
                modifier = Modifier.padding(top = 6.dp).clickable(enabled = !busy, role = Role.Button) {
                    if (showing) {
                        showing = false
                    } else if (translated != null) {
                        showing = true
                    } else {
                        busy = true
                        error = null
                        scope.launch {
                            runCatching { Translate.translate(text, l) }
                                .onSuccess { translated = it; showing = true }
                                .onFailure { error = "No se pudo traducir. Toca para reintentar." }
                            busy = false
                        }
                    }
                },
            )
        }
    }
}
