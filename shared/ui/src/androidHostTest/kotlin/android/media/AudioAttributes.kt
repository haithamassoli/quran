package android.media

/** For the host tests, as [MediaPlayer]: the builder of the host's android.jar returns nothing to go on with. */
internal class AudioAttributes {
    class Builder {
        fun setUsage(
            @Suppress("unused") usage: Int,
        ) = this

        fun setContentType(
            @Suppress("unused") type: Int,
        ) = this

        fun build() = AudioAttributes()
    }
}
