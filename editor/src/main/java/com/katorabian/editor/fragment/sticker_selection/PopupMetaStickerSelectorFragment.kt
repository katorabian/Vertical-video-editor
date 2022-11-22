package com.katorabian.editor.fragment.story_editor

import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Keep
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.katorabian.editor.R
import com.katorabian.editor.databinding.FragmentPopupMetaStickerSelectorBinding
import com.katorabian.editor.databinding.ItemMetaStickerSelectorBinding
import com.katorabian.editor.core.helpers.UiHelper.goProfile
import com.katorabian.editor.fragment.story_editor.PopupLikesFragment
import com.katorabian.editor.fragment.story_editor.UserViewModel
import kotlinx.parcelize.Parcelize

class PopupMetaStickerSelectorFragment: BottomSheetDialogFragment() {

    private var _binding: FragmentPopupMetaStickerSelectorBinding? = null
    private val binding get() = _binding!!

    private var result: Result? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.Theme_editor_Dark_TransparentBottomSheetDialogTheme)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPopupMetaStickerSelectorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val inflater = LayoutInflater.from(view.context)
        Result.values().forEach { result ->
            when (result) {
                Result.LOCATION -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    setText(R.string.add_location)
                    setCompoundDrawablesWithIntrinsicBounds(
                        R.drawable.ic_pin_story_loc, 0, 0, 0
                    )
                }
                Result.HASHTAG -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    text = "#"
                    textSize = resources.getDimension(R.dimen.sp_10)
                }
                Result.TAG -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    setText(R.string.reference)
                }
                Result.CANCEL -> null
            }?.setOnClickListener {
                it.setBackgroundResource(R.drawable.bt_app_gradient)
                finishWith(result)
            }
        }
    }

    private fun finishWith(result: Result) {
        binding.emptyHolder.isClickable = true
        binding.emptyHolder.isFocusable = true
        this.result = result
        view
            ?.postDelayed({ dismissPopup() }, 200)
            ?: run { dismissPopup() }
    }

    private fun dismissPopup() {
        findNavController().previousBackStackEntry?.savedStateHandle?.set(
            RESULT,
            result?: Result.CANCEL
        )
        dismiss()
    }



    override fun onDestroyView() {
        super.onDestroyView()
        findNavController().previousBackStackEntry?.savedStateHandle?.set(
            RESULT,
            result?: Result.CANCEL
        )
        _binding = null
    }

    companion object {
        const val RESULT = "meta_sticker_selector_result"

        @Keep
        @Parcelize
        enum class Result: Parcelable {
            LOCATION,
            HASHTAG,
            TAG,
            CANCEL
        }

        fun observePopupMetaStickerSelectorFragmentNavigation(
            fragment: Fragment,
            onResult: (Result) -> Unit
        ) {
            val savedStateHandle = fragment
                .findNavController()
                .currentBackStackEntry
                ?.savedStateHandle

            val livedata = savedStateHandle?.getLiveData<Result>(RESULT)
            livedata?.observe(fragment.viewLifecycleOwner, onResult)
        }
    }
}