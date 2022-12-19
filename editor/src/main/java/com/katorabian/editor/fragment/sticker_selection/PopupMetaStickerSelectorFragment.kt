package com.katorabian.editor.fragment.story_editor

import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Keep
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.katorabian.editor.R
import com.katorabian.editor.common.utils.ui.popBackStack
import com.katorabian.editor.common.utils.ui.saveResultCurrentNavigation
import com.katorabian.editor.databinding.FragmentPopupMetaStickerSelectorBinding
import com.katorabian.editor.databinding.ItemMetaStickerSelectorBinding
import kotlinx.parcelize.Parcelize

class PopupMetaStickerSelectorFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentPopupMetaStickerSelectorBinding? = null
    private val binding get() = checkNotNull(_binding)

    private var result: ResultPopupMetaStickerSelectorFragment =
        ResultPopupMetaStickerSelectorFragment.CANCEL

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
        ResultPopupMetaStickerSelectorFragment.values().forEach { result ->
            when (result) {
                ResultPopupMetaStickerSelectorFragment.LOCATION -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    setText(R.string.add_location)
                    setCompoundDrawablesWithIntrinsicBounds(
                        R.drawable.ic_pin_story_loc, 0, 0, 0
                    )
                }

                ResultPopupMetaStickerSelectorFragment.HASHTAG -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    text = "#"
                    textSize = resources.getDimension(R.dimen.sp_10)
                }

                ResultPopupMetaStickerSelectorFragment.TAG -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    setText(R.string.reference)
                }

                ResultPopupMetaStickerSelectorFragment.CANCEL -> null
            }?.setOnClickListener {
                it.setBackgroundResource(R.drawable.bt_app_gradient)
                finishWith(result)
            }
        }
    }

    private fun finishWith(result: ResultPopupMetaStickerSelectorFragment) {
        binding.emptyHolder.isClickable = true
        binding.emptyHolder.isFocusable = true
        this.result = result
        popBackStack()
    }

    override fun onDestroy() {
        super.onDestroy()
        saveResultCurrentNavigation(result)
        _binding = null
    }
}

@Keep
@Parcelize
enum class ResultPopupMetaStickerSelectorFragment : Parcelable {
    LOCATION,
    HASHTAG,
    TAG,
    CANCEL
}