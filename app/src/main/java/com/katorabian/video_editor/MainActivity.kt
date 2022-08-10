package com.katorabian.video_editor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.katorabian.editor.core.presentation.activity_viewmodels.UserPostsViewModel
import com.katorabian.editor.core.presentation.appbar.AppBarController
import com.katorabian.editor.helper.VideoEditorKeys.BROADCAST_ACTION
import com.katorabian.editor.helper.VideoEditorKeys.PARAM_COVER_RESULT
import com.katorabian.editor.helper.VideoEditorKeys.PARAM_RESULT
import com.katorabian.editor.helper.VideoEditorKeys.SAVE_TO_STORAGE
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : AppCompatActivity(), AppBarController {
    private val postViewModel by viewModel<UserPostsViewModel>()

    private val exportReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent ?: return
            val path = intent.getStringExtra(PARAM_RESULT)
            val pathCover = intent.getStringExtra(PARAM_COVER_RESULT)
            val saveToStorage = intent.getBooleanExtra(SAVE_TO_STORAGE, false)
            val filePath = when {
                pathCover != null && (saveToStorage || path == null) -> pathCover
                path != null -> path
                else -> return
            }
            postViewModel.saveContent(filePath)
            Toast.makeText(
                this@MainActivity,
                com.katorabian.editor.R.string.saved_to_gallery,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val filter = IntentFilter(BROADCAST_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(exportReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(exportReceiver, filter)
        }
    }

    override fun onDestroy() {
        unregisterReceiver(exportReceiver)
        super.onDestroy()
    }

    override fun hideAppBar() = Unit

    override fun showAppBar() = Unit
}