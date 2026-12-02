package android.webkit

/** Android's abstract error has a package-private constructor in the SDK. */
class TestWebResourceError : WebResourceError() {
    override fun getErrorCode() = -2
    override fun getDescription(): CharSequence = "No connection"
}
