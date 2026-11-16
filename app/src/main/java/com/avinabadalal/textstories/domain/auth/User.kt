package com.avinabadalal.textstories.domain.auth

/** The signed-in user. */
data class User(
    val uid: String,
    val displayName: String,
    val email: String,
)
