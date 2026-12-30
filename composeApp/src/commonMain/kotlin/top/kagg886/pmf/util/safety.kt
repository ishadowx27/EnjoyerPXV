package top.kagg886.pmf.util

import androidx.compose.ui.graphics.Color
import kotlin.time.Instant
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import top.kagg886.pixko.module.illust.Illust

/** How explicit a post is, shown as the color of its frame. */
enum class Safety(val frame: Color) {
    SAFE(Color(0xFF2E9E4F)), // green
    QUESTIONABLE(Color(0xFFFFA000)), // orange-yellow: Pixiv's "sensitive" level, still all-ages
    R18(Color(0xFFFF1744)), // bright red
    R18G(Color(0xFF000000)), // never shown
}

private object InstantText : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("InstantText", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}

/** Reads Pixiv post data the same way the Pixiv library does (used for fields the library keeps private). */
val pixivJson = Json {
    ignoreUnknownKeys = true
    serializersModule = SerializersModule { contextual(InstantText) }
}

/** Picks a single number out of a post without turning the whole post into text first (lists ask this constantly). */
@OptIn(ExperimentalSerializationApi::class)
private class SanityReader : AbstractEncoder() {
    override val serializersModule = pixivJson.serializersModule
    var level: Int? = null
        private set

    override fun encodeElement(descriptor: SerialDescriptor, index: Int) = descriptor.getElementName(index) == "sanity_level"
    override fun encodeInt(value: Int) {
        level = value
    }
    override fun encodeValue(value: Any) = Unit
    override fun encodeNull() = Unit
}

/** Pixiv's sanity level (2 = safe, 4 = sensitive, 6 = very sensitive), a field the Pixiv library keeps private. */
private fun Illust.sanityLevel(): Int {
    val quick = runCatching { SanityReader().also { Illust.serializer().serialize(it, this) }.level }.getOrNull()
    if (quick != null) return quick
    return runCatching {
        pixivJson.encodeToJsonElement(Illust.serializer(), this).jsonObject["sanity_level"]?.jsonPrimitive?.intOrNull
    }.getOrNull() ?: 2
}

val Illust.safety: Safety
    get() = when {
        isR18G -> Safety.R18G
        isR18 -> Safety.R18
        sanityLevel() >= 4 -> Safety.QUESTIONABLE
        else -> Safety.SAFE
    }
