package com.katorabian.editor.fragment.story_editor

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.katorabian.editor.databinding.FragmentPopupFolderSelectBinding
import com.katorabian.editor.model.entity.Folder
import com.katorabian.editor.core.helpers.PresentationHelpers.queryImagesFolders
import com.katorabian.editor.core.helpers.PresentationHelpers.queryVideosFolders
import com.katorabian.editor.fragment.story_editor.adapter.BrvahFolderAdapter

class PopupFolderSelectFragment : BottomSheetDialogFragment() {
    private var _binding: FragmentPopupFolderSelectBinding? = null
    private val binding get() = checkNotNull(_binding)

    private val adapter = BrvahFolderAdapter(::setResultForParent)

    private val galleryFolder = Folder.BASE_FOLDER

    private val foldersSet: MutableSet<Folder> = mutableSetOf()

    private fun setResultForParent(folder: Folder) {
        requireActivity().supportFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(
                Folder::class.java.simpleName to folder,
            )
        )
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
        binding.apply {
            rvFolder.adapter = adapter
        }
        loadFolders()
    }

    private fun loadFolders() {
        foldersSet += queryVideosFolders(activity?.contentResolver)
        foldersSet += queryImagesFolders(activity?.contentResolver)
        addDataAdapter()
    }

    private fun addDataAdapter() {
        val folderList = foldersSet.toMutableList()
        folderList.sortBy { it.name }
        val folders = mutableListOf(galleryFolder) + folderList

        adapter.setNewInstance(folders.toMutableList())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "REQUEST_KEY"
    }
}