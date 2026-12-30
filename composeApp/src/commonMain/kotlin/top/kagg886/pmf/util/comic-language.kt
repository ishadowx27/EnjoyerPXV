package top.kagg886.pmf.util

/*
 * What comics from Japan, Korea and China need before and after translating: sounds and moans stay as they're drawn,
 * watermarks aren't speech, and punctuation follows English comic lettering.
 */

private const val HEARTS = "♡♥❤💕💗💖"
private val decoration = Regex("[\\s!-/:-@\\[-`{-~、。，．・…‥！？!?「」『』（）“”〜～~ー―—－♪♫☆★♡♥❤💕💗💖\uFE0F]+")

/** Katakana to hiragana, so each sound is listed once. */
private fun String.toHiragana() = map { if (it in '\u30A1'..'\u30F6') it - 0x60 else it }.joinToString("")

/** Only the letters, without punctuation, long-vowel marks or hearts. */
private fun String.lettersOnly() = replace(decoration, "")

private fun Char.isKatakanaLetter() = this in '\u30A1'..'\u30FA'

// Moans and gasps are built from these letters only...
private val moanLetters = Regex("[あいうえおぁぃぅぇぉんっはひふへほぐくむゃゅょぷ]+")

// ...but so are these everyday words, which do get translated.
private val notMoans = setOf(
    "うん", "ううん", "うんうん", "はい", "はいはい", "いい", "いいえ", "いえ", "いえいえ", "ふん", "ふうん", "ふふん",
    "ほん", "へん", "いん", "おん", "はん", "うんっ", "ううんっ", "ふんっ", "うーん", "ほんほん", "んっと", "えん", "ひんい",
)

private val breathing = Regex("(はぁ|はあ|はっ|ふぅ|ふう|ぜぇ|ぜえ){2,}っ?")

// Sound-effect stems (plap, squelch, thump, ...), in hiragana.
private const val STEMS =
    "ぱんっ|ぱちゅ|ばちゅ|ばちん|ぱちん|どちゅ|とちゅ|ずちゅ|ずちゃ|ぐちゅ|ぐちゃ|ぐちょ|くちゅ|くちゃ|ぬちゅ|ぬちゃ|にちゃ|ねちゃ|ぬぷ|ずぷ|ずぶ|ずぼ|ぬぽ|" +
        "びくん|びく|ぴくん|ぴく|びゅる|びゅっ|びゅ|どぴゅ|どぷ|どくん|どくっ|ごぽ|こぽ|ごぷ|ちゅぷ|ちゅぱ|ちゅぽ|じゅる|じゅぷ|じゅぽ|ちゅるる|れろ|べろ|" +
        "どきん|ごくん|ごくり|ごくっ|がたん|がたっ|ぎしっ|ぎし|ぎゅう|ぎゅっ|ぎゅ|むにゅ|むにっ|ぷるん|ぶるん|たぷん|たぷ|たゆん|ざわっ|しーん|がちゃん|がちゃ|ばたん|ばたっ|" +
        "きゅん|ぞくっ|ずずず|ごごご|どどど|ずんっ|どすん|どさっ|ばきっ|ぴんぽん|かちゃ|かちっ|こんこん|ばんっ|どんっ|とんっ|ぴちゃ|ぽたっ|しゅる|するる|ごりっ|ぐりっ|ぐっぽ|ぐぽ"

// These are only sounds when repeated (パン is also bread, どき isn't a word by itself).
private const val REPEATED_STEMS =
    "ぱん|ばん|どん|とん|こん|どき|どく|ごく|がた|ざわ|ぞく|むに|もみ|ぷる|ぶる|にや|ぽた|とろ|かち|ぬる|ごり|ぐり|ちゅ|ごし|さわ|ばしゃ|どぼ|じわ|ぱち"

private val soundWord = Regex("(?:(?:$STEMS)[るぅうん]*っ?|(?:$REPEATED_STEMS)っ?(?=$REPEATED_STEMS|っ))+(?:$REPEATED_STEMS)?っ?")
private val repeated = Regex("(.{1,4}?)\\1+.?")

// Repeated words people do say.
private val notSounds = setOf(
    "どんどん", "ぱぱ", "まま", "だめだめ", "いやいや", "もしもし", "はいはい", "やだやだ", "いろいろ", "ほらほら", "ねえねえ", "ねぇねぇ", "まだまだ",
    "そうそう", "まあまあ", "まぁまぁ", "だめ", "いや", "やだ", "はい", "まて", "えっ", "これ", "それ", "あれ", "こら", "おい", "ここ", "なな", "もも",
    "きき", "ばば", "じじ", "ちち", "はは", "みみ", "ねえ", "すき", "すきすき", "いく", "いくいく", "きて", "もっと", "もっともっと",
)

private val koreanMoan = Regex("[아앙앗하학악흐흣읏응으흑읍항핫허억엉잇힛흥흡윽앆]{2,}")
private val notKoreanMoans = setOf("아하", "하하", "하하하", "응응", "허허", "허허허", "흐흐", "흐흐흐", "으응", "아아", "흥흥", "으으")
private val koreanSound = Regex("(?:퍽|팍|찰싹|철썩|철퍽|쿵|쾅|질척|질퍽|찌걱|쪽|쪼옥|츄릅|츕|두근|움찔|꿀꺽|벌컥|덜컹|덜컥|쑤컹|푹|뷰릇|울컥|부르르|주르륵|스윽|달칵|찌릿)+")
private val chineseMoan = Regex("[啊嗯哈唔呜嗚呃噢喔呀哼咿嗬]{2,}")
private val notChineseMoans = setOf("哈哈", "哈哈哈", "嗯嗯", "哈哈哈哈", "哼哼", "啊哈", "哎呀")
private val chineseSound = Regex("[啪砰咚噗嗤滋咕啾唧呲轰轟噜嚕叽嘰扑撲]{1,}")

/** True for moans, gasps and sound effects, which stay the way the artist drew them. */
fun isSound(text: String): Boolean {
    val letters = text.lettersOnly()
    if (letters.isEmpty()) return false
    if (koreanSound.matches(letters) || (koreanMoan.matches(letters) && letters !in notKoreanMoans)) return true
    if (chineseSound.matches(letters) || (chineseMoan.matches(letters) && letters !in notChineseMoans)) return true
    val kana = letters.toHiragana()
    if (kana.any { it !in '\u3041'..'\u3096' }) return false
    // "ん?" and "うん?" are questions, not moans.
    val asks = text.any { it == '?' || it == '？' }
    if (moanLetters.matches(kana) && kana !in notMoans && !asks) {
        if ('ん' in kana || text.any { it in HEARTS } || breathing.matches(kana)) return true
    }
    if (kana in notSounds) return false
    if (soundWord.matches(kana)) return true
    // Katakana that repeats itself, or a short burst ending in ッ, is nearly always a sound effect.
    return letters.all { it.isKatakanaLetter() } && ((kana.length >= 4 && repeated.matches(kana)) || (kana.length in 3..5 && kana.endsWith('っ') && kana.dropLast(1) !in notSounds))
}

private val markPhrases = Regex(
    "無断(転載|使用|複製|掲載|配布|学習|利用)|転載(禁|不可|厳|・)|学習(禁|不可|利用|使用)|再配布|二次配布|自作発言|" +
        "무단|재업로드|불펌|퍼가지|AI ?학습|禁止(转载|轉載|商用|二改)|[请請]勿(转载|轉載|商用|盗)|未[经經](授权|授權|允许)|[严嚴]禁|" +
        "do ?not ?(re|use|copy|steal)|no ?ai|https?:|www\\.|[a-z0-9]\\.(com|net|jp|me|cn|kr)\\b|©|ⓒ|fanbox|patreon|fantia|gumroad|sample",
    RegexOption.IGNORE_CASE,
)
private val markWords = listOf("無断", "転載", "禁止", "学習", "複製", "配布", "AI", "ＡＩ")
private val handle = Regex("[@＠][A-Za-z0-9_ ]{3,}")
private val siteNames = Regex("(?i)\\b(pixiv|twitter|skeb|weibo|lofter|postype)\\b|微博|サンプル|ファンボ")

/** True for "don't repost" notices, account names, web addresses and the like. */
fun isWatermark(text: String): Boolean {
    if (markPhrases.containsMatchIn(text)) return true
    if (text.length <= 40 && markWords.count { it in text } >= 2) return true
    return text.length <= 30 && (handle.containsMatchIn(text) || (text.length <= 16 && siteNames.containsMatchIn(text)))
}

/** A line of dialogue with the moans and sounds around it set aside. */
class PeeledText(val before: String, val speech: String, val after: String)

private val clause = Regex("[^、。，．…‥！？!?♡♥❤💕💗💖♪\\s・]+[、。，．…‥！？!?♡♥❤💕💗💖♪\\s・]*")

/** Splits off sounds at the start and end ("あん♡ だめ…" keeps "あん♡"); only the speech is translated. */
fun peelSounds(text: String): PeeledText {
    val lead = text.takeWhile { !it.isLetterOrDigit() }
    val clauses = clause.findAll(text.drop(lead.length)).map { it.value }.toMutableList()
    if (clauses.joinToString("").length != text.length - lead.length) return PeeledText("", text, "")
    // The longest run of sounds at each end, so "はぁ…はぁ…" counts as one.
    val head = (clauses.size downTo 1).firstOrNull { n -> isSound(clauses.take(n).joinToString("")) } ?: 0
    val before = clauses.take(head).joinToString("")
    repeat(head) { clauses.removeAt(0) }
    val tail = (clauses.size downTo 1).firstOrNull { n -> isSound(clauses.takeLast(n).joinToString("")) } ?: 0
    val after = clauses.takeLast(tail).joinToString("")
    repeat(tail) { clauses.removeAt(clauses.lastIndex) }
    val speech = clauses.joinToString("")
    return if (before.isEmpty()) PeeledText("", lead + speech, after) else PeeledText(lead + before, speech, after)
}

/** Makes comic lettering easier to translate: stretched letters, dots and marks are shortened. */
fun prepareComicText(text: String): String = text
    .replace(Regex("[・･]{2,}|[.．]{3,}|[…‥]+"), "…")
    .replace(Regex("([ー〜～~っッ])\\1+"), "$1")
    .replace(Regex("([ぁぃぅぇぉァィゥェォ])\\1+"), "$1")
    .replace('！', '!')
    .replace('？', '?')
    .replace(Regex("[$HEARTS♪\uFE0F]"), "")
    .trim()

/** English comic punctuation: "..." and "?!", no stray spaces, no leftover Japanese marks. */
fun tidyComicEnglish(english: String): String = english
    .replace("…", "...").replace("。", ". ").replace("、", ", ")
    .replace('！', '!').replace('？', '?').replace('〜', '~').replace('～', '~')
    .replace(Regex("[「『]"), "\"").replace(Regex("[」』]"), "\"")
    .replace(Regex("\\.{4,}|\\.( \\.){2,}"), "...")
    .replace(Regex("([!?]) +(?=[!?])"), "$1")
    .replace(Regex("!+\\?+[!?]*"), "?!").replace(Regex("\\?+!+[!?]*"), "?!")
    .replace(Regex("([!?])\\1{2,}"), "$1$1")
    .replace(Regex("[ \\t]+([,.!?])"), "$1")
    .replace(Regex("[ \\t]{2,}"), " ")
    .trim()

/** Puts a translated line back together, with its sounds, hearts and notes in place. */
fun assembleComicLine(peeled: PeeledText, english: String): String {
    val marks = peeled.speech.filter { it in HEARTS || it == '♪' }
    return listOf(peeled.before.trim(), tidyComicEnglish(english) + marks, peeled.after.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" ")
}

/** Instructions for the AI translator, which sees a whole page at once so it can follow the conversation. */
const val COMIC_RULES =
    "You translate Japanese manga, Korean manhwa and Chinese manhua into English for a professional release. " +
        "You get a JSON array holding the text of every speech bubble and caption on ONE page, in approximate reading order. " +
        "The text was read by a machine, so silently correct obvious misreadings from context.\n" +
        "Rules:\n" +
        "- Read the whole page first. Work out who is speaking to whom, and keep names, pronouns, relationships, tone and " +
        "running jokes consistent. Japanese, Korean and Chinese often leave out the subject: supply the right one from context.\n" +
        "- One sentence may run across several bubbles. Translate it so the pieces still read as one sentence, each in its own place.\n" +
        "- Write natural spoken English that fits the character (polite, rough, childish, flustered). Never translate word for word.\n" +
        "- Keep lines short enough for a speech bubble.\n" +
        "- Use English comic punctuation: \"...\" for pauses and trailing off, \"--\" for interruptions, \"?!\" for shock, " +
        "stutters as \"W-wait\". Keep hearts and music notes.\n" +
        "- Items may come with the color of their lettering. The same color is the same speaker, and a different color is " +
        "someone else. Often black (or blue) is a man and pink (or red) a woman; use that for pronouns and voice unless the text says otherwise.\n" +
        "- Keep honorifics such as -san, -chan, -kun, senpai, oppa, noona and gege when used with a name or as an address.\n" +
        "- Leave moans, gasps and sound effects exactly as written, in the original script.\n" +
        "- Never add notes, explanations or romanization.\n" +
        "Reply with only a JSON array of strings: exactly one translation per item, same order, same length."
