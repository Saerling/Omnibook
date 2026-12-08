package com.saerling.omnibook.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

// Lectura tolerante del JSON de las APIs: si falta un campo devuelve null en vez de fallar.
fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
fun JsonObject.int(k: String): Int? = (this[k] as? JsonPrimitive)?.intOrNull
fun JsonObject.bool(k: String): Boolean? = (this[k] as? JsonPrimitive)?.booleanOrNull
fun JsonObject.obj(k: String): JsonObject? = this[k] as? JsonObject
fun JsonObject.arr(k: String): JsonArray? = this[k] as? JsonArray
fun JsonArray.objs(): List<JsonObject> = mapNotNull { it as? JsonObject }
/** Número aunque venga como texto (YouTube manda las estadísticas como "12345"). */
fun JsonObject.num(k: String): Long? = (this[k] as? JsonPrimitive)?.content?.toLongOrNull()
