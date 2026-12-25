package io.github.alexanderop.landing

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.os.ParcelFileDescriptor
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

data class Take(val pcm: ShortArray, val report: Analysis)
fun ShortArray.bytes(): ByteArray = ByteBuffer.allocate(size*2).order(ByteOrder.LITTLE_ENDIAN).also {
    it.asShortBuffer().put(this)
}.array()

fun speechClient(german: Boolean) = SpeechRecognition.getClient(speechRecognizerOptions {
    locale = if (german) Locale.GERMANY else Locale.US
    preferredMode = SpeechRecognizerOptions.Mode.MODE_BASIC
})

// A slow or unavailable recognizer must never interrupt the local recording.
private suspend fun transcribe(chunks: Channel<ByteArray>, german: Boolean): Transcript = coroutineScope {
    speechClient(german).use { client ->
        if (client.checkStatus() != FeatureStatus.AVAILABLE) return@coroutineScope Transcript()
        val (read, write) = ParcelFileDescriptor.createPipe()
        val writer = launch(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.AutoCloseOutputStream(write).use { out ->
                    for (chunk in chunks) out.write(chunk)
                }
            }
        }
        try {
            AudioSource.fromPfd(read, AudioSource.Mode.STREAMING).use { source ->
                val request = speechRecognizerRequest {
                    audioSource = source
                    recognitionOptions { enableWordTiming = true }
                }
                val lines = mutableListOf<String>()
                val words = mutableListOf<Word>()
                client.startRecognition(request).collect { result ->
                    if (result is SpeechRecognizerResponse.FinalTextResponse) {
                        lines += result.text
                        words += result.wordTimings.map { Word(it.text, it.timestampMs.toInt()) }
                    }
                }
                Transcript(lines.joinToString(" "), words)
            }
        } finally {
            read.close()
            writer.cancel()
            write.close()
        }
    }
}

class Capture {
    val stop = AtomicBoolean()
    suspend fun record(context: Context, speech: Boolean, german: Boolean, target: String,
        tick: (Int, Float) -> Unit): Take = withContext(Dispatchers.IO) {
        check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val raw = context.getSystemService(AudioManager::class.java)
            .getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val recorder = AudioRecord.Builder().setAudioSource(if (raw) MediaRecorder.AudioSource.UNPROCESSED
            else MediaRecorder.AudioSource.VOICE_RECOGNITION)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(maxOf(16000,min*2)).build()
        val chunks = Channel<ByteArray>(50)
        val recognition = if (speech) async { runCatching { transcribe(chunks, german) }.getOrNull() } else null
        val samples = ShortArray(RATE * LIMIT)
        var used = 0
        try {
            recorder.startRecording()
            check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            var route: Int? = null
            while (!stop.get() && used < samples.size) {
                ensureActive()
                val count = recorder.read(samples,used,minOf(1600,samples.size-used))
                check(count > 0 && recorder.activeRecordingConfiguration?.isClientSilenced != true)
                val device = recorder.routedDevice?.id
                check(route == null || device == null || route == device)
                if (device != null) route = device
                val chunk = samples.copyOfRange(used,used+count)
                used += count
                if (recognition?.isActive == true && chunks.trySend(chunk.bytes()).isFailure) recognition.cancel()
                tick(used / 16,chunk.maxOf { kotlin.math.abs(it.toInt()) } / 32768f)
            }
        } finally {
            chunks.close()
            recorder.release()
        }
        tick(-1,0f)
        val text = withTimeoutOrNull(3500) { runCatching { recognition?.await() }.getOrNull() }
        recognition?.cancel()
        ensureActive()
        val pcm = samples.copyOf(used)
        Take(pcm,analyze(pcm,text ?: Transcript(),target))
    }
}

class Playback(private val context: Context) {
    private var track: AudioTrack? = null
    private var player: MediaPlayer? = null
    private var voice: android.speech.tts.TextToSpeech? = null
    private var token = 0
    fun stop() {
        token++
        track?.release()
        track = null
        player?.release()
        player = null
        voice?.shutdown()
        voice = null
    }

    fun play(samples: ShortArray, start: Int = 0, end: Int = samples.size/16) {
        stop()
        val offset = (start*16).coerceIn(0,samples.size)
        val n = (end*16).coerceAtMost(samples.size) - offset
        if (n <= 0) return
        val output = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(n*2).setTransferMode(AudioTrack.MODE_STATIC).build()
        track = output
        check(output.write(samples,offset,n) == n)
        output.play()
    }

    fun sample(res: Int) {
        stop()
        player = MediaPlayer.create(context,res)
        player?.start()
    }

    fun say(text: String, german: Boolean, failed: () -> Unit) {
        stop()
        val generation = token
        voice = android.speech.tts.TextToSpeech(context) { status ->
            context.mainExecutor.execute {
                if (generation != token) return@execute
                val engine = voice
                val language = if (german) "de" else "en"
                val local = engine?.voices?.firstOrNull { !it.isNetworkConnectionRequired && it.locale.language == language }
                if (status != 0 || local == null || engine.setVoice(local) < 0 ||
                    engine.speak(text,0,null,"example") < 0) failed()
            }
        }
    }
}
