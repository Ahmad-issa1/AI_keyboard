package com.wasimaster.wmkeyboard.core.localllm

import android.content.Context
import java.io.File

/**
 * The NPU runtime on disk, ready for `Backend.NPU(dir)` (#804): on a
 * Snapdragon LiteRT's Qualcomm dispatch library and the QNN libraries, on a
 * Dimensity or a Tensor only LiteRT's dispatch library for that vendor, which
 * drives the phone's own NeuroPilot or Tensor TPU drivers.
 *
 * The build packages them all as
 * compressed assets under [ASSET_DIR], each named `<library>.bin` so AGP
 * compresses it (it stores a `.so` uncompressed even in assets), not as
 * native libraries: there they
 * would be stored uncompressed, about 50 MB instead of 14, and the runtime
 * could not use them from inside the APK anyway. The DSP half (the skel) is
 * read off the filesystem through `ADSP_LIBRARY_PATH`, and LiteRT opens the
 * rest by path from the directory it is given. So they are copied out once
 * per install of the app into no-backup storage, and the copy is redone after
 * every app update.
 *
 * On Play the assets arrive in the on-demand `:feature:npu` split; [directory]
 * asks for it and answers null until it is there, which the engine treats as
 * "no NPU this time" and runs on the GPU or CPU instead.
 */
object NpuRuntime {

    /**
     * Where the build puts the files: `wmkeyboard.npu-runtime` in build-logic.
     * Named for the vendor it first held; the other vendors' dispatch
     * libraries sit beside Qualcomm's.
     */
    private const val ASSET_DIR = "npu/qualcomm"

    private const val STAMP_FILE = ".installed"

    /**
     * The directory holding [soc]'s runtime, with its ARM libraries already
     * loaded into this process, or null when there is no usable runtime: not
     * in this build, not yet downloaded from Play, or not loadable on this
     * phone. Copies up to ~50 MB the first time after an install or update, so
     * never on the main thread.
     */
    @Synchronized
    /**
     * Why the NPU runtime for [soc] did not arrive, as a sentence, with how to
     * run the model meanwhile; null while it is on its way or nothing failed.
     * Read for the message instead of "if it is downloading" (Telegram 12443).
     */
    fun failure(context: Context, soc: String): String? {
        return null
    }

    /**
     * Whether [soc]'s runtime is already on the phone, asking for nothing: for
     * a feature the NPU only speeds up (the upscaler), which uses the runtime
     * when another feature brought it and never fetches it or asks for
     * Qualcomm's licence on its own. [directory] may still answer null.
     */
    fun installed(soc: String): Boolean {
        return false
    }

    fun directory(context: Context, soc: String): File? {
        return null
    }

    /**
     * Copies [names] out of the app's assets into a fresh [dir]. Into a
     * sibling first and renamed into place, so a copy cut short by the process
     * dying never passes for a complete one.
     */
    /**
     * One runtime file from the app's assets. The asset manager sees a Play
     * split once SplitCompat has added it; a split installed while this
     * process was running may not be there yet, so the installed APKs are
     * read directly as well.
     */
    /**
     * Loads the ARM libraries from [dir] into this process. The HTP library
     * opens its stub by name, and an app cannot add a directory to the
     * linker's search path; a library already loaded under that name is what
     * a by-name open finds. False when one does not load: the phone lacks
     * `libcdsprpc.so`, or the files do not match it.
     */
    private fun preload(dir: File, names: List<String>): Boolean = runCatching {
        for (name in names) {
            // The skel is Hexagon code for the DSP, and a dispatch library
            // is LiteRT's to open from the directory it is told about.
            if (name.endsWith("Skel.so") || name in DISPATCH_LIBRARIES) continue
            System.load(File(dir, name).absolutePath)
        }
        true
    }.getOrDefault(false)

    /**
     * The gate whose presence says this build has native delivery at all:
     * every build that pins NPU libraries pins this one.
     */
    private const val DELIVERED_GATE = NpuSupport.GATE

    private val DISPATCH_LIBRARIES = NpuVendor.entries.map { it.dispatchLibrary }.toSet()

    /**
     * [directory] on a build with native delivery: on a Snapdragon the shared
     * libraries and this chip's stub and skel are separate gates, fetched
     * from Qualcomm's and Google's Maven repositories once the user has
     * accepted Qualcomm's licence; on a Dimensity or a Tensor the vendor's
     * dispatch library is a gate of its own from Google's, with no licence to
     * accept. Either way already in app storage, so nothing is unpacked.
     */
    /** When this install was last updated: a new app version brings new libraries. */
    private fun installStamp(app: Context): String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime.toString()
    }.getOrDefault("0")
}
