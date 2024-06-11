package com.katorabian.editor.fragment.sticker_selection

import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Keep
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.katorabian.editor.common.extensions.popBackStack
import com.katorabian.editor.common.extensions.saveResultCurrentNavigation
import com.katorabian.editor.databinding.FragmentPopupMetaStickerSelectorBinding
import com.katorabian.editor.databinding.ItemMetaStickerSelectorBinding
import kotlinx.parcelize.Parcelize
import com.katorabian.editor.R as CoreR

class PopupMetaStickerSelectorFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentPopupMetaStickerSelectorBinding? = null
    private val binding get() = checkNotNull(_binding)

    private var result: ResultPopupMetaStickerSelectorFragment =
        ResultPopupMetaStickerSelectorFragment.CANCEL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(
            STYLE_NORMAL,
            CoreR.style.Theme_Editor_BottomSheet
        )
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
                    setText(CoreR.string.location_variant)
                    setCompoundDrawablesWithIntrinsicBounds(
                        CoreR.drawable.ic_widget_location, 0, 0, 0
                    )
                }

                ResultPopupMetaStickerSelectorFragment.HASHTAG -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    setText(CoreR.string.hashtag)
                    setCompoundDrawablesWithIntrinsicBounds(
                        CoreR.drawable.ic_widget_hashtag, 0, 0, 0
                    )
                }

                ResultPopupMetaStickerSelectorFragment.TAG -> ItemMetaStickerSelectorBinding.inflate(
                    inflater, binding.flexboxStickers, true
                ).metaSelectorButton.apply {
                    setText(CoreR.string.reference)
                    setCompoundDrawablesWithIntrinsicBounds(
                        CoreR.drawable.ic_widget_tag, 0, 0, 0
                    )
                }

                ResultPopupMetaStickerSelectorFragment.CANCEL -> null
            }?.setOnClickListener {
                it.setBackgroundResource(CoreR.drawable.bt_app_gradient)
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

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        saveResultCurrentNavigation(result)
        super.onDestroy()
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