package com.katorabian.editor.fragment.folder_selection

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.katorabian.editor.common.extensions.saveResultPreviousNavigation
import com.katorabian.editor.core.helpers.PresentationHelpers.queryImagesFolders
import com.katorabian.editor.core.helpers.PresentationHelpers.queryVideosFolders
import com.katorabian.editor.core.presentation.component.media_selector.adapter.Folder
import com.katorabian.editor.databinding.FragmentPopupFolderSelectBinding
import com.katorabian.editor.adapter.BrvahFolderAdapter
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PopupFolderSelectFragment : BottomSheetDialogFragment() {
    private var _binding: FragmentPopupFolderSelectBinding? = null
    private val binding
        get() = checkNotNull(_binding)

    private val adapter = BrvahFolderAdapter(::setResultForParent)

    private var initBlockJob: Job? = null
    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(
            "PopupFolderSelectFragment error",
            null,
            throwable
        )
    }

    private fun setResultForParent(folder: Folder) {
        saveResultPreviousNavigation(folder)
        findNavController().popBackStack()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentPopupFolderSelectBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        init()
    }

    private fun init() {
        binding.rvFolder.adapter = adapter

        binding.progress.isVisible = true
        if (initBlockJob?.isActive == true) return
        initBlockJob =
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO + coroutineExceptionHandler) {
                val folders = loadFolders()
                withContext(Dispatchers.Main) {
                    adapter.setNewInstance(folders.toMutableList())
                    binding.progress.isGone = true
                }
            }
    }

    private fun loadFolders(): List<Folder> {
        val foldersSet = mutableSetOf<Folder>()
        foldersSet += queryVideosFolders(activity?.contentResolver)
        foldersSet += queryImagesFolders(activity?.contentResolver)
        val folderList = foldersSet.distinctBy { it.id }.toMutableList()
        folderList.sortBy { it.name }
        return mutableListOf(Folder.BASE_FOLDER) + folderList
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}