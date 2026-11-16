package com.avinabadalal.textstories.domain.script

/** Returns the copy of this script that is handed to other people; the author's email is blanked unless [includeEmail]. */
fun Script.forSharing(includeEmail: Boolean): Script = if (includeEmail) this else copy(createdByEmail = "")
