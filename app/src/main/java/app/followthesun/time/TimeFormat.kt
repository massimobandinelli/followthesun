package app.followthesun.time

/** "5:40 PM" from minutes past midnight — wraps into 0..1439 first. */
fun formatMinutesOfDay(minutes: Int): String {
    val t = ((minutes % 1440) + 1440) % 1440
    val hour24 = t / 60
    val minute = t % 60
    val amPm = if (hour24 < 12) "AM" else "PM"
    val hour12 = when (val h = hour24 % 12) {
        0 -> 12
        else -> h
    }
    return "%d:%02d %s".format(hour12, minute, amPm)
}
