package com.katorabian.editor.fragment.sticker_selection

import android.app.Dialog
import android.os.Bundle
import android.os.Parcelable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.annotation.Keep
import androidx.fragment.app.DialogFragment
import com.katorabian.editor.common.extensions.saveResultCurrentNavigation
import com.katorabian.editor.databinding.FragmentMetaLocationSelectorBinding
import kotlinx.parcelize.Parcelize

class MetaLocationSelectorFragment : DialogFragment() {
    private val address get() = arguments?.getString(ADDRESS_KEY).toString()

    private var _binding: FragmentMetaLocationSelectorBinding? = null
    private val binding get() = checkNotNull(_binding)

    private var result: ResultMetaLocationSelectorFragment? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog =
            Dialog(requireContext(), com.katorabian.editor.R.style.DialogBlurred)
        dialog.window?.requestFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMetaLocationSelectorBinding.inflate(
            inflater, container, false
        )
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding?.also {
            it.tvLocationStickerLight.text = address
            it.tvLocationStickerLight.setOnClickListener {
                result = ResultMetaLocationSelectorFragment.LIGHT
                dismiss()
            }
            it.tvLocationStickerDark.text = address
            it.tvLocationStickerDark.setOnClickListener {
                result = ResultMetaLocationSelectorFragment.DARK
                dismiss()
            }
            it.tvLocationStickerContrast.text = address
            it.tvLocationStickerContrast.setOnClickListener {
                result = ResultMetaLocationSelectorFragment.CONTRAST
                dismiss()
            }
            it.tvLocationStickerTextGradient.text = address
            it.tvLocationStickerTextGradient.setOnClickListener {
                result = ResultMetaLocationSelectorFragment.TEXT_GRADIENT
                dismiss()
            }
//            it.tvLocationStickerTextGradient.let { textView ->
//                val paint: TextPaint = textView.paint
//                val width: Float = paint.measureText(textView.toString())
//
//                val textShader: Shader = LinearGradient(0f, 0f, width, textView.textSize, intArrayOf(
//                    Color.parseColor("#8913FC"),
//                    Color.parseColor("#00BFFC")), null, Shader.TileMode.CLAMP)
//                textView.paint.shader = textShader
//            }
        }
    }

    override fun getTheme(): Int {
        return com.katorabian.editor.R.style.DialogTransparentAccent
    }

    override fun onStart() {
        super.onStart()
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
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        saveResultCurrentNavigation(result)
        super.onDestroy()
    }

    companion object {
        @Keep
        private const val ADDRESS_KEY = "address"
    }
}

@Keep
@Parcelize
enum class ResultMetaLocationSelectorFragment : Parcelable {
    LIGHT,
    DARK,
    CONTRAST,
    TEXT_GRADIENT
}