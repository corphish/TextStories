package com.avinabadalal.textstories.data.ai

/**
 * Tells apart edits that only change the structure or settings of a script from edits that need new wording.
 * The on-device model's safety policy often refuses prompts that ask it to write dialogue, so only the first kind is
 * tried on-device first; anything that needs new text goes straight to the cloud model.
 */
internal object EditIntent {

    /** Words of requests that change structure, timing or settings without writing any text. */
    private val structuralWords = Regex(
        "\\b(rename|renam\\w*|remove|delete|drop|move|reorder|swap|switch|theme|dark|light|font|bigger|smaller|" +
            "delay|pause|typing|shake|shaking|zoom|read receipt|group chat|title|story name|chat name)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Words of requests that ask for new or reworded text. */
    private val writingWords = Regex(
        "\\b(write|rewrite|reword|rephrase|reply|respond|say|says|tell|joke|funn\\w*|roast|insult|dialogue|" +
            "conversation|message about|text about|wording|sound\\w*)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** True if [prompt] looks like an edit that needs no new wording, so the on-device model can try it first. */
    fun needsNoNewText(prompt: String): Boolean = structuralWords.containsMatchIn(prompt) && !writingWords.containsMatchIn(prompt)
}
