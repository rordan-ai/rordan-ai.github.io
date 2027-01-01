package inc.`fun`.joyride

import android.content.Context
import inc.`fun`.joyride.skydive.WakePolicy
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.IOException

/** Loads the pinned APK asset, never a model from external storage or the internet. */
internal class OfflineWakeEngine private constructor(
    private val name:String, private val model: Model, private val recognizer: Recognizer
) : AutoCloseable {
    companion object {
        private const val ASSET = "model-en-us"
        private const val LIMIT = 150L * 1024 * 1024

        @Synchronized private fun prepare(context: Context, active: () -> Boolean): File {
            val base = context.noBackupFilesDir
            val target = File(base, "wake-model-en-us-0.15")
            val stamp = File(target, ".ready")
            if (!active()) throw IOException("Canceled")
            if (stamp.isFile && stamp.readText() == "0.15") return target
            val temp = File(base, "wake-model-en-us-0.15.tmp")
            temp.deleteRecursively()
            if (!temp.mkdirs()) throw IOException("Model directory unavailable")
            var bytes = 0L
            var files = 0
            fun copy(path: String, dest: File, depth: Int) {
                if (!active() || depth > 12 || files > 512) throw IOException("Model loading denied")
                val children = context.assets.list(path) ?: throw IOException("Asset unavailable")
                if (children.isNotEmpty()) {
                    if (!dest.isDirectory && !dest.mkdirs()) throw IOException("Model directory unavailable")
                    for (name in children) {
                        if (!name.matches(Regex("[A-Za-z0-9_.-]+")) || name == "." || name == "..")
                            throw IOException("Unexpected model path")
                        copy("$path/$name", File(dest, name), depth+1)
                    }
                } else {
                    files++
                    context.assets.open(path).use { input ->
                        dest.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                if (!active()) throw IOException("Canceled")
                                val n = input.read(buffer)
                                if (n < 0) break
                                bytes += n
                                if (bytes > LIMIT) throw IOException("Model too large")
                                output.write(buffer, 0, n)
                            }
                        }
                    }
                }
            }
            try {
                copy(ASSET, temp, 0)
                if (!File(temp, "am/final.mdl").isFile || !File(temp, "conf/model.conf").isFile ||
                    !active()) throw IOException("Incomplete model")
                File(temp, ".ready").writeText("0.15")
                target.deleteRecursively()
                if (!temp.renameTo(target)) throw IOException("Cannot install local model")
                return target
            } finally { temp.deleteRecursively() }
        }

        fun open(context: Context, name:String, active: () -> Boolean): OfflineWakeEngine {
            val path = prepare(context, active)
            LibVosk.vosk_set_log_level(-1)
            val model = Model(path.absolutePath)
            try {
                if (!active()) throw IOException("Canceled")
                val recognizer = Recognizer(model, 16000f, WakePolicy.grammar(name))
                try {
                    recognizer.setWords(true)
                    return OfflineWakeEngine(name, model, recognizer)
                } catch (e: Throwable) {
                    recognizer.close()
                    throw e
                }
            } catch (e: Throwable) { model.close(); throw e }
        }
    }

    /** Stable partial matches may open the confirmation UI, never a sharing session. */
    private var repeats=0
    private var last=""
    var finalized=0
        private set
    fun accept(samples: ShortArray, length: Int): Boolean {
        if (!recognizer.acceptWaveForm(samples, length)) {
            val partial=WakePolicy.candidate(JSONObject(recognizer.partialResult).optString("partial"))
            repeats=if(partial==last && (partial=="hey $name" || partial=="hi $name"))repeats+1 else 0
            last=partial
            return repeats>=2
        }
        last="";repeats=0
        val result = JSONObject(recognizer.result)
        if(result.optString("text").isNotBlank())finalized++
        val list = result.optJSONArray("result") ?: return false
        var offset=0
        var end=list.length()
        while(offset<end && list.getJSONObject(offset).optString("word")=="[unk]")offset++
        while(end>offset && list.getJSONObject(end-1).optString("word")=="[unk]")end--
        if (end-offset != 2) return false
        val words = Array(2) { list.getJSONObject(offset+it).optString("word", "") }
        val conf = DoubleArray(2) { list.getJSONObject(offset+it).optDouble("conf", Double.NaN) }
        return WakePolicy.matches(name,WakePolicy.candidate(result.optString("text", "")), words, conf)
    }
    override fun close() { try { recognizer.close() } finally { model.close() } }
}
