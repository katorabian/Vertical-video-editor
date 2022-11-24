package com.katorabian.editor.fragment.story_editor

import android.app.Dialog
import android.os.Bundle
import android.os.Parcelable
import android.view.*
import androidx.annotation.Keep
import androidx.fragment.app.DialogFragment
import com.katorabian.editor.R
import com.katorabian.editor.common.utils.ui.saveResultCurrentNavigation
import com.katorabian.editor.databinding.FragmentMetaLocationSelectorBinding
import kotlinx.parcelize.Parcelize

class MetaLocationSelectorFragment : DialogFragment(), View.OnClickListener {

    private var _binding: FragmentMetaLocationSelectorBinding? = null
    private val binding get() = _binding!!

    private var result: ResultMetaLocationSelectorFragment? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = Dialog(requireContext(), R.style.DialogBlurred)
        dialog.window?.requestFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMetaLocationSelectorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun getTheme(): Int {
        return R.style.DialogBlurred
    }

    override fun onStart() {
        dialog?.apply {
            this.window?.apply {
                setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setGravity(Gravity.CENTER)
                setClipToOutline(false)
            }
        }
        super.onStart()
    }

    override fun onClick(view: View?) {
        result = when (view?.id) {
            R.id.tv_location_sticker_light -> ResultMetaLocationSelectorFragment.LIGHT
            R.id.tv_location_sticker_dark -> ResultMetaLocationSelectorFragment.DARK
            R.id.tv_location_sticker_contrast -> ResultMetaLocationSelectorFragment.CONTRAST
            R.id.tv_location_sticker_text_gradient -> ResultMetaLocationSelectorFragment.LIGHT_TEXT_GRADIENT
            else -> null
        }
        dismiss()
    }

    override fun onDestroy() {
        super.onDestroy()
        saveResultCurrentNavigation(result)
        _binding = null
    }
}

@Keep
@Parcelize
enum class ResultMetaLocationSelectorFragment : Parcelable {
    LIGHT,
    DARK,
    CONTRAST,
    LIGHT_TEXT_GRADIENT
}