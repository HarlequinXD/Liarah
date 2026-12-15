package com.harlequinxd.liarah.brain

data class NewNote(val category: String, val text: String, val key: String? = null)

/**
 * Liarah's notebook. Two layers:
 *  1. Instant pattern matching on every message ("my name is…", "I love…", "my cat…").
 *  2. Every few messages the model itself re-reads the recent chat in the background
 *     and writes down anything worth remembering (see LiarahBrain).
 */
object NoteTaker {

    private fun clean(s: String): String =
        s.trim().trimEnd('.', '!', '?', ',', ';', '~', ' ').replace(Regex("\\s+"), " ")

    private fun cut(s: String, max: Int = 60): String? {
        val c = clean(s.split(Regex("[.,!?\\n]| but | because | and i | so i ")).first())
        return c.takeIf { it.length in 2..max }
    }

    private val rules: List<Pair<Regex, (MatchResult) -> NewNote?>> = listOf(
        Regex("\\b(?:my name is|call me|i'm called|i am called)\\s+([a-z][a-z' -]{1,24})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1], 24)?.split(" ")?.take(2)?.joinToString(" ")?.replaceFirstChar { it.uppercase() }
                ?.let { NewNote("about", "Name is $it", "name") }
        },
        Regex("\\bi(?: really| absolutely)? (?:love|like|adore|enjoy)\\s+(?!you\\b)(.{2,60})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1])?.let { NewNote("likes", "Likes $it") }
        },
        Regex("\\bi(?: really)? (?:hate|dislike|can't stand|cannot stand|don't like|do not like)\\s+(?!you\\b)(.{2,60})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1])?.let { NewNote("dislikes", "Dislikes $it") }
        },
        Regex("\\bmy fav(?:ou?rite)? ([a-z ]{2,20}?) is (.{2,40})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            val what = clean(m.groupValues[1])
            cut(m.groupValues[2], 40)?.let { NewNote("likes", "Favourite $what: $it", "fav-${what.lowercase()}") }
        },
        Regex("\\bi (?:work as|am working as|'m working as) (?:an? )?(.{2,40})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1], 40)?.let { NewNote("about", "Works as $it", "job") }
        },
        Regex("\\bi work (?:at|for) (.{2,40})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1], 40)?.let { NewNote("about", "Works at $it", "workplace") }
        },
        Regex("\\bi (?:live in|'m from|am from|grew up in) (.{2,40})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1], 40)?.let { NewNote("about", "Lives in / from $it", "home") }
        },
        Regex("\\bi(?:'m| am) (\\d{2}) (?:years old|yo)\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            NewNote("about", "Is ${m.groupValues[1]} years old", "age")
        },
        Regex("\\bmy birthday is (.{3,30})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1], 30)?.let { NewNote("about", "Birthday: $it", "birthday") }
        },
        Regex("\\bmy (dog|cat|puppy|kitten|bunny|rabbit|hamster|bird|parrot|pet)(?:'s name is| is called| is named| named)\\s+([a-z][a-z'-]{1,20})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            val pet = m.groupValues[1].lowercase()
            val name = m.groupValues[2].replaceFirstChar { it.uppercase() }
            NewNote("people", "Has a $pet named $name", "pet-${name.lowercase()}")
        },
        Regex("\\bmy (mom|mum|mother|dad|father|sister|brother|wife|husband|son|daughter|best friend|friend|boss|grandma|grandpa)(?:'s name is| is called| is named| named)\\s+([a-z][a-z'-]{1,20})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            val who = m.groupValues[1].lowercase()
            val name = m.groupValues[2].replaceFirstChar { it.uppercase() }
            NewNote("people", "Their $who is $name", "person-$who-${name.lowercase()}")
        },
        Regex("\\bi(?:'m| am) (?:studying|learning) (.{2,40})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            cut(m.groupValues[1], 40)?.let { NewNote("life", "Studying / learning $it") }
        },
        Regex("\\bi have (?:an? )?(exam|interview|test|date|appointment|trip|meeting|game|match|concert) (.{0,30})", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            val rest = cut(m.groupValues[2], 30)?.let { " $it" } ?: ""
            NewNote("life", "Has a ${m.groupValues[1].lowercase()}$rest")
        },
    )

    private val junk = setOf("it", "that", "this", "them", "him", "her", "to", "you", "so much", "a lot", "the way")

    fun extract(message: String): List<NewNote> {
        val out = mutableListOf<NewNote>()
        for ((regex, build) in rules) {
            regex.findAll(message).forEach { m ->
                val n = build(m) ?: return@forEach
                val tail = n.text.substringAfter(' ').lowercase()
                if (tail !in junk && n.text.length <= 80) out += n
            }
        }
        return out.distinctBy { it.text.lowercase() }
    }

    /** Parses the model's "- fact" list from a background note-taking pass. */
    fun parseModelNotes(raw: String): List<NewNote> =
        raw.lines()
            .map { it.trim() }
            .filter { it.startsWith("-") || it.startsWith("•") || it.startsWith("*") }
            .map { clean(it.trimStart('-', '•', '*', ' ')) }
            .filter { it.length in 6..100 && !it.equals("none", true) && !it.contains("liarah", true) }
            .take(5)
            .map { NewNote(guessCategory(it), it.replaceFirstChar { c -> c.uppercase() }) }

    private fun guessCategory(t: String): String {
        val l = t.lowercase()
        return when {
            Regex("\\b(likes?|loves?|enjoys?|favou?rite)\\b").containsMatchIn(l) -> "likes"
            Regex("\\b(dislikes?|hates?|can't stand)\\b").containsMatchIn(l) -> "dislikes"
            Regex("\\b(mom|mum|dad|sister|brother|friend|wife|husband|son|daughter|dog|cat|pet|boss)\\b").containsMatchIn(l) -> "people"
            Regex("\\b(name|lives|from|works|job|age|years old|birthday)\\b").containsMatchIn(l) -> "about"
            else -> "life"
        }
    }

    fun categoryTitle(c: String) = when (c) {
        "about" -> "About you"
        "likes" -> "You like"
        "dislikes" -> "You dislike"
        "people" -> "People & pets"
        "life" -> "Your life lately"
        else -> "Other notes"
    }

    val categoryOrder = listOf("about", "likes", "dislikes", "people", "life", "custom")
}
