package com.avinabadalal.textstories.domain.script

/** Publishes scripts to the public node and resolves published scripts by share id. */
interface SharedScriptRepository {

    /**
     * Copies [script] from the user's private storage to the public node, replacing an earlier published copy.
     * The author's email is blanked unless [includeEmail].
     *
     * @return the share id, which identifies the published script in [shareLink].
     */
    suspend fun publish(script: Script, includeEmail: Boolean): String

    /**
     * Loads a published script.
     *
     * @return the script, or null if no script was published under [shareId].
     * @throws UnsupportedSchemaVersionException if the script was made with a newer app version.
     */
    suspend fun fetch(shareId: String): Script?
}

/** The deep link that opens the published script [shareId] in the app. */
fun shareLink(shareId: String): String = "textstories://script/$shareId"
