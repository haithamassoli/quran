package com.haithamassoli.aywabayan.data.study

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class PosixTafsirFilesTest : TafsirFilesContractTest() {
    override val files: TafsirFiles = platformTafsirFiles()

    override fun temporaryDirectory(): String =
        "${NSTemporaryDirectory()}tafsir-files-${NSUUID().UUIDString}".also(files::createDirectories)

    override fun writeText(
        path: String,
        text: String,
    ) {
        check(
            NSString
                .create(
                    string = text,
                ).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null),
        )
    }

    override fun readText(path: String): String =
        checkNotNull(NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null))
}
