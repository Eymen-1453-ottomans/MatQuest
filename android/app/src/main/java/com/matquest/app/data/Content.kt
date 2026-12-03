/*
 * Content.kt — MatQuest
 *
 * Salt-okunur müfredat içeriği (10. sınıf, Maarif Modeli). Uygulamanın assets klasöründeki
 * JSON dosyalarından yüklenir — Mac sürümü (mac/ klasörü) ile birebir aynı dosyalar:
 *   • assets/content.json   → 9 kıta (Hazırlık + 7 tema + Final): dersler, bilmeceler, bosslar
 *   • assets/questions.json → konu × zorluk (1–3), adım adım çözümlü ~4500 soru
 */
package com.matquest.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ───────────────────────────── Kıta

@Serializable
data class Continent(
    val id: String,
    val no: Int,
    val name: String,
    val unit: String,
    val emoji: String,
    val colors: List<String>,      // arka plan degradesi (koyu → açık)
    val accent: String,            // vurgu rengi
    val story: String,
    val gate: String,              // şifreli kapının adı
    val boss: Boss,
    val levels: List<Topic>,
    val lesson: List<ConceptCard>,
    val riddles: List<Riddle>,
    val outcomes: List<String>,    // belgede yazan kazanımlar
    val single: Boolean,           // true → konu başına tek bölüm (Hazırlık & Final)
) {
    val isFinal: Boolean get() = id == "final"

    /** "Tema 4 · Nicelikler ve Değişimler" → "Nicelikler ve Değişimler" */
    val shortUnit: String get() = unit.split("·").last().trim()

    val allGens: List<String> get() = levels.flatMap { it.gens }

    /** Yol düğümleri: Ders → her konu (Temel + Usta) → Karışık Tekrar → Şifreli Kapı → Boss */
    val nodes: List<PathNode> by lazy {
        val out = mutableListOf(PathNode(0, NodeKind.LESSON, "Ders: $shortUnit", "📖"))
        var k = 0
        levels.forEachIndexed { i, topic ->
            if (single) {
                k++
                out += PathNode(out.size, NodeKind.LEVEL, topic.title, "$k", i, Tier.SINGLE,
                    if (isFinal) Ramp.FINAL else Ramp.SINGLE)
            } else {
                for ((tier, ramp) in listOf(Tier.BASIC to Ramp.BASIC, Tier.MASTER to Ramp.MASTER)) {
                    k++
                    out += PathNode(out.size, NodeKind.LEVEL, "${topic.title} · ${tier.label}", "$k", i, tier, ramp)
                }
            }
        }
        out += PathNode(out.size, NodeKind.REVIEW, "Karışık Tekrar", "🔁")
        out += PathNode(out.size, NodeKind.RIDDLE, gate, "🔐")
        out += PathNode(out.size, NodeKind.BOSS, boss.name, boss.emoji)
        out
    }
}

@Serializable data class Boss(val name: String, val emoji: String, val taunt: String)
@Serializable data class Topic(val title: String, val gens: List<String>)
@Serializable data class ConceptCard(val id: String, val title: String, val body: String, val formula: String, val example: String)
@Serializable data class Riddle(val story: String, val q: String, val a: Int, val hint: String, val sol: String)

// ───────────────────────────── Harita düğümü

enum class NodeKind { LESSON, LEVEL, REVIEW, RIDDLE, BOSS }

enum class Tier(val label: String) { BASIC("Temel"), MASTER("Usta"), SINGLE("") }

data class PathNode(
    val index: Int,
    val kind: NodeKind,
    val title: String,
    val icon: String,
    val topicIndex: Int = 0,
    val tier: Tier = Tier.SINGLE,
    val ramp: List<Int> = emptyList(),   // bölümdeki soruların zorluk sırası
)

/** Zorluk rampaları — kısa bölümler, hiç bilmeyen öğrenciye göre ayarlı. */
object Ramp {
    val BASIC = listOf(1, 1, 1, 2, 2)      // Temel: önce çözümlü örnek + kolay sorular
    val MASTER = listOf(2, 2, 3, 3, 3)     // Usta
    val SINGLE = listOf(1, 1, 2, 2, 3)     // Hazırlık
    val FINAL = listOf(2, 3, 3, 3, 3, 3)   // Final
    val REVIEW = listOf(1, 2, 2, 3, 3, 3)  // Karışık tekrar
}

// ───────────────────────────── Soru

@Serializable data class TwoWayTable(val head: List<String>, val rows: List<List<String>>)

/** Soru bankasındaki bir soru (kısa anahtarlar JSON'u küçük tutmak için). */
@Serializable
data class Question(
    val t: String,                  // soru metni
    val a: String,                  // doğru cevap
    val c: List<String>,            // 4 şık
    val s: List<String>,            // adım adım çözüm
    val h: String,                  // ipucu
    val tb: TwoWayTable? = null,    // iki yönlü tablo
    val code: String? = null,       // algoritma kodu (Tema 5)
) {
    val key: String get() = t + (code ?: "") + (tb?.rows?.toString() ?: "")
}

/** Oturumdaki soru örneği: karıştırılmış şıklar, zorluk ve tekrar bilgisiyle. */
data class LiveQuestion(
    val q: Question,
    val gen: String,
    val difficulty: Int,
    val choices: List<String>,
    val isRetry: Boolean = false,
    val uid: Long = nextUid(),
) {
    companion object {
        private var counter = 0L
        @Synchronized fun nextUid() = ++counter
    }
}

// ───────────────────────────── İçerik deposu

@Serializable private data class ContentRoot(val continents: List<Continent>)

class ContentStore(contentJson: String, questionsJson: String) {
    private val json = Json { ignoreUnknownKeys = true }

    val continents: List<Continent> = json.decodeFromString<ContentRoot>(contentJson).continents
    private val bank: Map<String, Map<String, List<Question>>> = json.decodeFromString(questionsJson)

    fun continent(id: String): Continent? = continents.firstOrNull { it.id == id }

    val allConcepts: List<Pair<Continent, ConceptCard>> by lazy {
        continents.flatMap { c -> c.lesson.map { c to it } }
    }
    val totalConcepts: Int get() = allConcepts.size
    val totalLevels: Int by lazy { continents.sumOf { c -> c.nodes.count { it.kind == NodeKind.LEVEL } } }
    val questionCount: Int by lazy { bank.values.sumOf { m -> m.values.sumOf { it.size } } }

    /** Konudan (gen) istenen zorlukta, [avoid] içinde olmayan rastgele bir soru. */
    fun question(gen: String, difficulty: Int, avoid: Set<String> = emptySet()): LiveQuestion? {
        val pool = bank[gen]?.get(difficulty.toString()) ?: bank[gen]?.get("2") ?: return null
        if (pool.isEmpty()) return null
        val fresh = pool.filter { it.key !in avoid }
        val q = (fresh.ifEmpty { pool }).random()
        return LiveQuestion(q, gen, difficulty, q.c.shuffled())
    }

    /** Bölüm soruları: rampadaki her zorluk için bir soru. */
    fun quiz(gens: List<String>, ramp: List<Int>, mixAll: Boolean): List<LiveQuestion> {
        val used = mutableSetOf<String>()
        val out = mutableListOf<LiveQuestion>()
        var pool = gens.shuffled().toMutableList()
        for (d in ramp) {
            if (pool.isEmpty()) pool = gens.shuffled().toMutableList()
            val g = if (mixAll) pool.removeAt(pool.lastIndex) else gens.random()
            question(g, d, used)?.let { used += it.q.key; out += it }
        }
        return out
    }
}

/** Türkçe büyük harf: i → İ, ı → I */
fun String.trUpper(): String = uppercase(java.util.Locale.forLanguageTag("tr-TR"))
