package app.homemanager.data.store

/** A small text file the app keeps on the device. The Android version uses AtomicFile. */
interface TextFile {
    fun read(): String?
    fun write(text: String)
    fun delete()
}

/** For tests and previews. */
class InMemoryTextFile(var text: String? = null) : TextFile {
    override fun read(): String? = text
    override fun write(text: String) {
        this.text = text
    }

    override fun delete() {
        text = null
    }
}
