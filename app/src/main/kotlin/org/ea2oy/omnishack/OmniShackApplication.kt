package org.ea2oy.omnishack

import android.app.Application

/**
 * Process-scoped Application owning the singleton [OmniShackController] so USB OTG attachments,
 * orientation changes, fontScale updates, or split-screen resizing on tablets NEVER spawn duplicate
 * Oboe audio engines or conflicting CAT RigControllers (Carbon Pre-Release Audit P0-03).
 */
class OmniShackApplication : Application() {
    val controller: OmniShackController by lazy { OmniShackController(applicationContext) }

    override fun onTerminate() {
        controller.release()
        super.onTerminate()
    }
}
