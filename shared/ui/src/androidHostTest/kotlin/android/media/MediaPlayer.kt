package android.media

/**
 * The player of a phone, for the host tests, which say themselves what becomes of a file. They find this class before
 * the one of the host's android.jar, a stub that does nothing.
 * It has as many functions as the app calls of the real one.
 */
@Suppress("TooManyFunctions")
internal class MediaPlayer {
    private var prepared: OnPreparedListener? = null
    private var sought: OnSeekCompleteListener? = null
    private var completed: OnCompletionListener? = null
    private var failed: OnErrorListener? = null

    val calls = mutableListOf<String>()
    var isPlaying = false
        private set
    private var isPrepared = false
    val currentPosition = 0
    val duration = 0

    init {
        all += this
    }

    /** What was asked for has arrived. */
    fun arrive() =
        when (calls.last().substringBefore(' ')) {
            "prepare" -> {
                isPrepared = true
                prepared?.onPrepared(this)
            }

            "seek" -> {
                sought?.onSeekComplete(this)
            }

            else -> {
                error("nothing is on its way after $calls")
            }
        }

    fun end() {
        isPlaying = false
        completed?.onCompletion(this)
    }

    fun breakOff() {
        fail()
        failed?.onError(this, 1, 0)
    }

    /** As [breakOff], but the app is not told yet. */
    fun fail() {
        isPlaying = false
        isPrepared = false
    }

    fun setAudioAttributes(
        @Suppress("unused") attributes: AudioAttributes,
    ) = Unit

    fun setDataSource(path: String) {
        calls += "open $path"
    }

    fun prepareAsync() {
        calls += "prepare"
    }

    fun seekTo(
        position: Long,
        @Suppress("unused") mode: Int,
    ) {
        check(isPrepared)
        calls += "seek $position"
    }

    fun start() {
        check(isPrepared)
        isPlaying = true
    }

    /** The real one goes into its error state instead. */
    fun pause() {
        check(isPlaying)
        isPlaying = false
    }

    fun reset() {
        fail()
    }

    fun release() {
        fail()
        calls += "release"
    }

    fun setOnPreparedListener(listener: OnPreparedListener) {
        prepared = listener
    }

    fun setOnSeekCompleteListener(listener: OnSeekCompleteListener) {
        sought = listener
    }

    fun setOnCompletionListener(listener: OnCompletionListener) {
        completed = listener
    }

    fun setOnErrorListener(listener: OnErrorListener) {
        failed = listener
    }

    fun interface OnPreparedListener {
        fun onPrepared(player: MediaPlayer)
    }

    fun interface OnSeekCompleteListener {
        fun onSeekComplete(player: MediaPlayer)
    }

    fun interface OnCompletionListener {
        fun onCompletion(player: MediaPlayer)
    }

    fun interface OnErrorListener {
        fun onError(
            player: MediaPlayer,
            what: Int,
            extra: Int,
        ): Boolean
    }

    companion object {
        val all = mutableListOf<MediaPlayer>()
    }
}
