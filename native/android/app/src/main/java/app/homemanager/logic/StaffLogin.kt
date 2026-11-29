package app.homemanager.logic

/** Rules for staff logins (docs/DATA_MODEL.md "Sign-in"). */
object StaffLogin {
    /** Reserved domain: no email is ever sent to it. */
    const val EMAIL_DOMAIN = "staff.home-manager.invalid"

    private val USERNAME = Regex("""^[a-z0-9][a-z0-9._-]{1,31}$""")
    private val PIN = Regex("""^\d{6}$""")

    fun normalizeUsername(username: String): String = username.trim().lowercase()

    fun isValidUsername(username: String): Boolean = USERNAME.matches(normalizeUsername(username))

    fun isValidPin(pin: String): Boolean = PIN.matches(pin)

    /** The auth email the app builds from a staff username. */
    fun emailFor(username: String): String = "${normalizeUsername(username)}@$EMAIL_DOMAIN"
}
