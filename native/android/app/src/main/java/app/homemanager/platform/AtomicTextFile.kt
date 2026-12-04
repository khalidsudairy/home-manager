package app.homemanager.platform

import android.util.AtomicFile
import app.homemanager.data.store.TextFile
import java.io.File
import java.io.FileNotFoundException

/** A [TextFile] in the app's private storage, written atomically so a crash never leaves half a file. */
class AtomicTextFile(file: File) : TextFile {
    private val atomic = AtomicFile(file)

    override fun read(): String? = try {
        atomic.readFully().toString(Charsets.UTF_8)
    } catch (_: FileNotFoundException) {
        null
    }

    @Synchronized
    override fun write(text: String) {
        val out = atomic.startWrite()
        try {
            out.write(text.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            throw e
        }
    }

    override fun delete() = atomic.delete()
}
