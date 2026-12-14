package com.infinovus.gameds

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
