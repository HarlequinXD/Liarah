package com.harlequinxd.liarah.brain

/** What one user message did to Liarah's heart. */
data class HeartReaction(
    val delta: Int,
    val mood: Mood,
    val newlyFoundLikes: List<Taste>,
    val newlyFoundDislikes: List<Taste>,
    val confession: Confession,
    /** Private note for the model about how she feels about this message. */
    val feeling: String,
)

enum class Confession { NONE, TOO_EARLY, FRIENDS_ONLY, ACCEPTED, ALREADY_TOGETHER }

/**
 * Deterministic, explainable affection system. The model never edits the score,
 * so the relationship can't be "jailbroken" by asking her to love you.
 */
object Affection {

    const val DAILY_GAIN_CAP = 70
    const val CONFESSION_MIN = 880

    private val kindWords = listOf(
        "thank", "thanks", "appreciate", "sweet", "kind of you", "proud of you", "you're amazing", "you are amazing",
        "you're the best", "you are the best", "glad", "happy to see", "missed you", "miss you", "good night", "goodnight",
        "good morning", "take care", "sorry", "hug", "hugs", "smile", "you're lovely", "you are lovely",
    )
    private val compliments = listOf(
        "cute", "pretty", "beautiful", "adorable", "lovely", "gorgeous", "smart", "clever", "funny", "precious", "wonderful",
    )
    private val rude = listOf(
        "shut up", "stupid", "idiot", "dumb", "useless", "hate you", "annoying", "boring", "go away", "ugly", "worthless",
        "pathetic", "loser", "trash",
    )
    private val confessionPhrases = listOf(
        Regex("\\bi (really )?(love|like) you\\b"), Regex("\\bi('m| am) in love with you\\b"),
        Regex("\\b(be|become) my (girlfriend|gf|partner|sweetheart|valentine)\\b"),
        Regex("\\bi have (a crush|feelings) (on|for) you\\b"), Regex("\\bwill you go out with me\\b"),
        Regex("\\bdate me\\b"),
    )
    private val sadWords = listOf("sad", "lonely", "depressed", "crying", "cried", "tired", "stressed", "anxious", "bad day", "hurt")

    private fun hits(text: String, words: List<String>) = words.count { Regex("\\b${Regex.escape(it)}").containsMatchIn(text) }

    fun react(
        message: String,
        affection: Int,
        stage: Stage,
        romanceEnabled: Boolean,
        confessed: Boolean,
        dailyGain: Int,
        foundLikes: Set<String>,
        foundDislikes: Set<String>,
    ): HeartReaction {
        val t = message.lowercase()
        val words = t.split(Regex("\\s+")).count { it.isNotBlank() }
        var plus = 0
        var minus = 0
        val feelings = mutableListOf<String>()
        var mood = Mood.HAPPY

        // just talking to her warms her heart a little
        if (words >= 3) plus += 1
        if (words >= 12) plus += 1

        val kind = hits(t, kindWords).coerceAtMost(3)
        if (kind > 0) { plus += kind * 2; feelings += "their warmth makes you happy"; mood = Mood.HAPPY }

        val comp = hits(t, compliments).coerceAtMost(2)
        if (comp > 0 && Regex("\\byou").containsMatchIn(t)) {
            plus += comp * 3
            feelings += "the compliment makes you blush"
            mood = if (stage.ordinal >= Stage.CLOSE_FRIEND.ordinal) Mood.LOVING else Mood.SHY
        }

        if ('?' in t && Regex("\\b(you|your|yourself)\\b").containsMatchIn(t)) {
            plus += 2; feelings += "you love that they're curious about you"
            if (mood == Mood.HAPPY) mood = Mood.CURIOUS
        }

        val likesMentioned = Persona.likes.filter { it.mentionedIn(t) }
        val newLikes = likesMentioned.filter { it.id !in foundLikes }
        if (likesMentioned.isNotEmpty()) {
            plus += 3 * likesMentioned.size.coerceAtMost(2) + 2 * newLikes.size
            feelings += "they mentioned something you adore (${likesMentioned.first().label.lowercase()})"
            mood = Mood.BUBBLY
        }

        val dislikesMentioned = Persona.dislikes.filter { it.mentionedIn(t) }
        val newDislikes = dislikesMentioned.filter { it.id !in foundDislikes }
        val rudeHits = hits(t, rude)
        if (rudeHits > 0) {
            minus += 10 + 4 * (rudeHits - 1)
            feelings += "their harsh words hurt you; you're quiet and a bit hurt but still kind"
            mood = if (rudeHits > 1) Mood.SAD else Mood.POUTY
        } else if (dislikesMentioned.isNotEmpty()) {
            minus += 2
            feelings += "they brought up something you don't like (${dislikesMentioned.first().label.lowercase()})"
            if (mood != Mood.BUBBLY) mood = Mood.POUTY
        }

        if (hits(t, sadWords) > 0 && rudeHits == 0) {
            plus += 1
            feelings += "they seem down; be soft and comforting"
            mood = Mood.CALM
        }

        // confessions
        var confession = Confession.NONE
        if (confessionPhrases.any { it.containsMatchIn(t) }) {
            confession = when {
                confessed -> Confession.ALREADY_TOGETHER
                !romanceEnabled -> Confession.FRIENDS_ONLY
                stage == Stage.CRUSH && affection >= CONFESSION_MIN -> Confession.ACCEPTED
                else -> Confession.TOO_EARLY
            }
            when (confession) {
                Confession.ACCEPTED -> { plus += 30; mood = Mood.LOVING; feelings += "they just confessed and you feel the same — you say yes, overjoyed and shy" }
                Confession.ALREADY_TOGETHER -> { plus += 4; mood = Mood.LOVING; feelings += "they said they love you; your heart melts" }
                Confession.TOO_EARLY -> { plus += 1; mood = Mood.SHY; feelings += "they confessed but you don't feel ready yet — be flustered, gentle and honest that you'd like to grow closer first" }
                Confession.FRIENDS_ONLY -> { mood = Mood.CALM; feelings += "they expressed love; you cherish them deeply as a friend and say so kindly" }
                Confession.NONE -> Unit
            }
        }

        // daily cap on gains keeps the bond growing over days, not minutes
        val room = (DAILY_GAIN_CAP - dailyGain).coerceAtLeast(0)
        val gain = if (confession == Confession.ACCEPTED) plus else plus.coerceAtMost(room)
        val delta = gain - minus

        if (feelings.isEmpty()) mood = if (stage.ordinal >= Stage.CRUSH.ordinal) Mood.LOVING else Mood.HAPPY

        return HeartReaction(
            delta = delta,
            mood = mood,
            newlyFoundLikes = newLikes,
            newlyFoundDislikes = newDislikes,
            confession = confession,
            feeling = feelings.joinToString("; "),
        )
    }
}
