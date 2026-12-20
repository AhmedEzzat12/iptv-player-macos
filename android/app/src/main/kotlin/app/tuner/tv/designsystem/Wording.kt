package app.tuner.tv.designsystem

/** "38 min left", "1 h 12 min left": how the design system writes the time left. */
fun timeLeft(seconds: Double): String {
    val minutes = Math.ceil(seconds / 60).toLong().coerceAtLeast(1)
    return if (minutes < 60) "$minutes min left" else if (minutes % 60 == 0L) "${minutes / 60} h left" else "${minutes / 60} h ${minutes % 60} min left"
}
