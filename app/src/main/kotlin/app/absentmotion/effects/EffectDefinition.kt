package app.absentmotion.effects

import app.absentmotion.model.XmlNode
import app.absentmotion.model.formatFloats
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class EffectParam(
    val id: String,
    val label: String,
    val kind: String,
    val default: String,
    val min: Float = -Float.MAX_VALUE,
    val max: Float = Float.MAX_VALUE,
    val step: Float = 0.01f,
    val percent: Boolean = false,
    val choices: List<Pair<String, String>> = emptyList(),
) {
    val type: String get() = when (kind) { "point" -> "vec2"; "xyz" -> "vec3"; "color" -> "color"; "switch" -> "bool"; else -> "float" }

    companion object {
        val Kinds = setOf("float", "angle", "point", "xyz", "color", "switch", "select")

        fun parse(json: JSONObject): EffectParam {
            val id = json.getString("id")
            val kind = json.getString("type")
            require(kind in Kinds) { "$id: unknown type $kind" }
            val d = json.opt("default")
            val default = when (kind) {
                "point" -> (d as JSONArray).let { formatFloats(floatArrayOf(it.getDouble(0).toFloat(), it.getDouble(1).toFloat())) }
                "xyz" -> (d as JSONArray).let { formatFloats(floatArrayOf(it.getDouble(0).toFloat(), it.getDouble(1).toFloat(), it.getDouble(2).toFloat())) }
                "color" -> (d as String).lowercase(Locale.US).let { if (it.length == 7) "#ff" + it.drop(1) else it }
                    .also { require(Regex("#[0-9a-f]{8}").matches(it)) { "$id: colour $d" } }
                "switch" -> (d == true || (d as? Number)?.toInt() == 1).toString()
                "select" -> (d as? Number)?.toInt()?.toString() ?: d?.toString() ?: "0"
                else -> formatFloats(floatArrayOf((d as Number).toFloat()))
            }
            val choicesArr = json.optJSONArray("choices")
            val choices = if (choicesArr != null) {
                List(choicesArr.length()) { i ->
                    val o = choicesArr.getJSONObject(i)
                    o.getString("label") to o.get("value").toString()
                }
            } else emptyList()
            return EffectParam(
                id,
                json.optString("label", id),
                kind,
                default,
                json.optDouble("min", -Float.MAX_VALUE.toDouble()).toFloat(),
                json.optDouble("max", Float.MAX_VALUE.toDouble()).toFloat(),
                json.optDouble("step", 0.01).toFloat(),
                percent = json.optBoolean("percent", false),
                choices = choices,
            )
        }
    }
}

data class EffectDefinition(
    val id: String,
    val key: String,
    val name: String,
    val category: String,
    val description: String,
    val params: List<EffectParam>,
    val sksl: String? = null,
    val native: Boolean = false,
    val status: String = "ok",
) {
    val available: Boolean get() = status == "ok"
    val thumbnail: String get() = "thumb/$key.png"

    fun instance(): XmlNode = XmlNode("effect", mapOf("id" to id, "hidden" to "false"), params.map {
        XmlNode("property", mapOf("name" to it.id, "type" to it.type, "value" to it.default))
    })

    fun runtimeXml(id: String = this.id): String = XmlNode("effect", listOfNotNull("id" to id, sksl?.let { "sksl" to it }).toMap(),
        params.map { XmlNode("param", mapOf("name" to it.id, "value" to it.default)) }).toXml()

    companion object {
        fun parse(json: JSONObject): EffectDefinition {
            val key = json.getString("id")
            val category = json.getString("category")
            require(category in EffectCatalog.Categories) { "$key: unknown category $category" }
            val params = json.optJSONArray("params") ?: JSONArray()
            val native = json.optBoolean("native")
            val sksl = json.optString("sksl").takeIf { it.isNotBlank() }
            require(native || sksl != null) { "$key: no shader" }
            return EffectDefinition("absent.$key", key, json.optString("name", key), category, json.optString("description"),
                List(params.length()) { EffectParam.parse(params.getJSONObject(it)) }, if (native) null else sksl, native)
        }
    }
}
