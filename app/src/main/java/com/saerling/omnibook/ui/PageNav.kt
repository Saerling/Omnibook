package com.saerling.omnibook.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.saerling.omnibook.data.Author
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.Picture
import com.saerling.omnibook.data.Post

/** Páginas que se abren encima de las pestañas: una publicación con sus comentarios, un perfil o Guardados. */
sealed interface Page {
    data class Detail(val post: Post) : Page
    data class Profile(val author: Author, val network: Network) : Page
    data object Saved : Page

    /** Mensajes directos de Bluesky. */
    data object Inbox : Page
    data class Chat(val with: Author, val convoId: String?) : Page
}

class PageNav(
    val post: (Post) -> Unit = {},
    val profile: (Author, Network) -> Unit = { _, _ -> },
    val saved: () -> Unit = {},
    val inbox: () -> Unit = {},
    val chat: (Author, String?) -> Unit = { _, _ -> },
    /** Abre Publicar para citar esta publicación (Bluesky). */
    val quote: (Post) -> Unit = {},
    /** Visor de fotos a pantalla completa, empezando en la foto [start]. */
    val image: (List<Picture>, Int) -> Unit = { _, _ -> },
    /** Busca algo (al tocar una etiqueta). */
    val search: (String) -> Unit = {},
    /** Abre Publicar con un texto ya escrito. */
    val compose: (String) -> Unit = {},
    /** Videos a pantalla limpia: se esconde el dock. */
    val immersive: (Boolean) -> Unit = {},
)

val LocalPageNav = staticCompositionLocalOf { PageNav() }

/** La versión más reciente de una publicación (con me gusta y respuestas al día). */
fun AppState.findPost(id: String): Post? =
    (pools.values.asSequence().flatten() + tabFeeds.values.asSequence().flatten() + search.posts.asSequence() +
        thread.nodes.asSequence().flatMap { sequenceOf(it.post) + it.children } + profile.info?.posts.orEmpty().asSequence() +
        settings.savedItems.asSequence().map { it.post })
        .firstOrNull { it.id == id }
