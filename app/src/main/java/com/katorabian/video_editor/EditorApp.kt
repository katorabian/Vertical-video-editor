package com.katorabian.video_editor

import android.app.Application
import com.katorabian.editor.common.utils.GetBuildConfig
import com.katorabian.editor.core.presentation.activity_viewmodels.UserPostsViewModel
import com.katorabian.editor.fragment.camera.CameraViewModel
import com.katorabian.editor.fragment.file_selection.FileSelectionViewModel
import com.katorabian.editor.fragment.file_selection.QueryFiles
import com.katorabian.editor.fragment.file_selection.QueryFilesImpl
import com.katorabian.editor.fragment.story_editor.StoryEditorViewModel
import com.katorabian.editor.helper.StoryCreatorNav
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.context.startKoin
import org.koin.dsl.module

class EditorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@EditorApp)
            modules(editorModule)
        }
    }
}

private val editorModule = module {
    single<GetBuildConfig> {
        object : GetBuildConfig {
            override fun getApplicationId(): String = BuildConfig.APPLICATION_ID
        }
    }
    single<QueryFiles> { QueryFilesImpl(androidContext().contentResolver) }
    single<StoryCreatorNav> { StoryCreatorNavImpl() }
    viewModel { CameraViewModel(get(), get()) }
    viewModel { FileSelectionViewModel(get(), get(), get()) }
    viewModel { StoryEditorViewModel(get()) }
    viewModel { UserPostsViewModel(androidApplication()) }
}