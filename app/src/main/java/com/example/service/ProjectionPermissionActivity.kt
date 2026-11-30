package com.example.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class ProjectionPermissionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PENDING_ACTION = "extra_pending_action"

        fun createIntent(context: Context, pendingAction: String): Intent {
            return Intent(context, ProjectionPermissionActivity::class.java).apply {
                putExtra(EXTRA_PENDING_ACTION, pendingAction)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        fun buildScreenCaptureIntent(context: Context): Intent {
            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                mgr.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            } else {
                mgr.createScreenCaptureIntent()
            }
        }
    }

    private var pendingAction: String = ScreenCaptureService.ACTION_START_RECORDING

    private val launcher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenCaptureService.launchWithProjection(
                context = applicationContext,
                action = pendingAction,
                resultCode = result.resultCode,
                resultData = result.data!!
            )
        } else {
            CaptureStateHolder.emitError("Screen capture permission was cancelled.")
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingAction = intent?.getStringExtra(EXTRA_PENDING_ACTION)
            ?: ScreenCaptureService.ACTION_START_RECORDING
        launcher.launch(buildScreenCaptureIntent(this))
    }
}
