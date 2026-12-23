package com.saerling.omnibook.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun f(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()

/** Círculo como trazado SVG (dos medias vueltas). */
fun circlePath(cx: Float, cy: Float, r: Float): String =
    "M${f(cx - r)} ${f(cy)}a${f(r)} ${f(r)} 0 1 0 ${f(2 * r)} 0a${f(r)} ${f(r)} 0 1 0 ${f(-2 * r)} 0z"

/** Rectángulo redondeado como trazado SVG. */
fun rectPath(x: Float, y: Float, w: Float, h: Float, r: Float): String =
    "M${f(x + r)} ${f(y)}h${f(w - 2 * r)}a${f(r)} ${f(r)} 0 0 1 ${f(r)} ${f(r)}v${f(h - 2 * r)}" +
        "a${f(r)} ${f(r)} 0 0 1 ${f(-r)} ${f(r)}h${f(-(w - 2 * r))}a${f(r)} ${f(r)} 0 0 1 ${f(-r)} ${f(-r)}" +
        "v${f(-(h - 2 * r))}a${f(r)} ${f(r)} 0 0 1 ${f(r)} ${f(-r)}z"

private fun icon(name: String, width: Float, filled: Boolean, paths: Array<out String>): ImageVector {
    val b = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    for (d in paths) {
        val nodes = PathParser().parsePathString(d).toNodes()
        if (filled) {
            b.addPath(pathData = nodes, fill = SolidColor(Color.White))
        } else {
            b.addPath(
                pathData = nodes,
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }
    return b.build()
}

private fun line(name: String, vararg paths: String, width: Float = 1.7f): ImageVector = icon(name, width, false, paths)
private fun solid(name: String, vararg paths: String): ImageVector = icon(name, 0f, true, paths)

/** Íconos de trazo fino dibujados a mano (no hay logos de ninguna red). */
object Ic {
    private const val HEART = "M12 20s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7.2a4.3 4.3 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z"
    private const val BOOKMARK = "M6.5 4h11v16l-5.5-3.8L6.5 20z"

    val Home by lazy { line("inicio", "M4 10.5L12 4l8 6.5V19a1 1 0 0 1-1 1h-4.5v-5.5h-5V20H5a1 1 0 0 1-1-1z") }
    val Layers by lazy { line("redes", "M12 3.5l8.5 4.5-8.5 4.5L3.5 8z", "M3.5 12.5L12 17l8.5-4.5", "M3.5 16.5L12 21l8.5-4.5") }
    val Video by lazy { line("videos", rectPath(5f, 3f, 14f, 18f, 4f), "M10.5 9.5l4 2.5-4 2.5z") }
    val Search by lazy { line("buscar", circlePath(11f, 11f, 6.5f), "M20 20l-4.2-4.2") }
    val Bell by lazy { line("actividad", "M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15z", "M10 21h4") }
    val Pencil by lazy { line("publicar", "M4 20h4L19 9l-4-4L4 16z", "M13.5 6.5l4 4") }
    val Sliders by lazy { line("mezcla", "M4 7h9M17 7h3M4 17h3M11 17h9", circlePath(15f, 7f, 2f), circlePath(9f, 17f, 2f), width = 1.8f) }
    val Plus by lazy { line("mas", "M12 5v14M5 12h14", width = 2f) }
    val Dots by lazy { solid("opciones", circlePath(5f, 12f, 1.6f), circlePath(12f, 12f, 1.6f), circlePath(19f, 12f, 1.6f)) }
    val Reply by lazy { line("responder", "M20 12a8 8 0 0 1-11.6 7.1L4 20l1-4.2A8 8 0 1 1 20 12z") }
    val Repost by lazy { line("republicar", "M17 3l3 3-3 3", "M4 11V9a3 3 0 0 1 3-3h13", "M7 21l-3-3 3-3", "M20 13v2a3 3 0 0 1-3 3H4") }
    val Heart by lazy { line("me_gusta", HEART) }
    val HeartFilled by lazy { solid("me_gusta_lleno", HEART) }
    val Bookmark by lazy { line("guardar", BOOKMARK) }
    val BookmarkFilled by lazy { solid("guardado", BOOKMARK) }
    val Share by lazy { line("compartir", "M12 4v11", "M7.5 8.5L12 4l4.5 4.5", "M5 14v5h14v-5") }
    val Views by lazy { line("vistas", "M5 20v-8M12 20V5M19 20v-5", width = 1.8f) }
    val Link by lazy { line("enlace", "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1", "M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1", width = 2f) }
    val Music by lazy { line("sonido", "M9 18V5l11-2v13", circlePath(6f, 18f, 3f), circlePath(17f, 16f, 3f), width = 2f) }
    val ArrowRight by lazy { line("ir", "M5 12h14M13 6l6 6-6 6", width = 2f) }
    val ChevronLeft by lazy { line("volver", "M15 5l-7 7 7 7", width = 1.9f) }
    val ChevronUp by lazy { line("arriba", "M6 15l6-6 6 6", width = 2f) }
    val ChevronDown by lazy { line("abajo", "M6 9l6 6 6-6", width = 2f) }
    val Close by lazy { line("cerrar", "M6 6l12 12M18 6L6 18", width = 2f) }
    val Check by lazy { line("listo", "M5 12.5l4.5 4.5L19 7.5", width = 2.4f) }
    val CheckAll by lazy { line("leido", "M2.5 12.5l4 4L15 8", "M11 16.5l1 1L21.5 8", width = 1.8f) }
    val Clock by lazy { line("reloj", circlePath(12f, 12f, 8f), "M12 8v4l3 2") }
    val External by lazy { line("abrir_app", "M14 4h6v6", "M20 4l-9 9", "M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5") }
    val Info by lazy { line("info", circlePath(12f, 12f, 9f), "M12 11v5M12 8h.01", width = 2f) }
    val Image by lazy { line("imagen", rectPath(3.5f, 5f, 17f, 14f, 3f), circlePath(9f, 10f, 1.6f), "M20.5 16l-5-5-8 8") }
    val Camera by lazy { line("video_corto", rectPath(3f, 6f, 13f, 12f, 3f), "M16 10.5l5-3v9l-5-3") }
    val Pin by lazy { line("ubicacion", "M12 21s-6.5-5.7-6.5-11a6.5 6.5 0 0 1 13 0c0 5.3-6.5 11-6.5 11z", circlePath(12f, 10f, 2.3f)) }
    val Play by lazy { solid("reproducir", "M8 5l11 7-11 7z") }
    val Pause by lazy { solid("pausa", rectPath(6f, 5f, 4f, 14f, 1f), rectPath(14f, 5f, 4f, 14f, 1f)) }
    val User by lazy { line("cuenta", circlePath(12f, 8f, 3.5f), "M5 20a7 7 0 0 1 14 0") }
    val Message by lazy { line("mensajes", "M4 7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z", "M4.5 7.5l7.5 5.5 7.5-5.5") }
    val Copy by lazy { line("copiar", rectPath(8.5f, 8.5f, 11f, 11f, 2.5f), "M15.5 8.5V7A2.5 2.5 0 0 0 13 4.5H7A2.5 2.5 0 0 0 4.5 7v6A2.5 2.5 0 0 0 7 15.5h1.5") }
    val Quote by lazy { line("citar", "M10 7.5H6.5a1.5 1.5 0 0 0-1.5 1.5v3a1.5 1.5 0 0 0 1.5 1.5H10zM10 7.5v5c0 2.4-1.200 3.700-3.500 4.200", "M19 7.5h-3.5A1.5 1.5 0 0 0 14 9v3a1.500 1.500 0 0 0 1.500 1.500H19zM19 7.500v5c0 2.400-1.200 3.700-3.500 4.200") }
    val Trash by lazy { line("borrar", "M5 7h14", "M10 11v6M14 11v6", "M6 7l1 12a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1l1-12", "M9 7V5h6v2") }
    val Logout by lazy { line("salir", "M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3", "M10 17l5-5-5-5", "M15 12H4") }
    val Refresh by lazy { line("recargar", "M19.5 12a7.5 7.5 0 1 1-2.2-5.3", "M19.5 4.5v4h-4") }
    val Globe by lazy { line("web", circlePath(12f, 12f, 8.5f), "M3.5 12h17", "M12 3.5c2.4 2.3 3.6 5.2 3.6 8.5s-1.2 6.2-3.6 8.5c-2.4-2.3-3.6-5.2-3.6-8.5s1.2-6.2 3.6-8.5z") }
}
