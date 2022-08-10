package com.katorabian.editor.core.presentation.component.photoEditor

import android.content.Context
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import com.katorabian.editor.R

class FontPickerAdapter internal constructor(
    private var context: Context,
    pickerFonts: List<Typeface>,
) : RecyclerView.Adapter<FontPickerAdapter.ViewHolder>() {
    private var inflater: LayoutInflater
    private val fontPickers: List<Typeface>
    private var onColorPickerClickListener: OnColorPickerClickListener? = null

    constructor(context: Context) : this(
        context,
        getFontIcon(context),
    ) {
        this.context = context
        inflater = LayoutInflater.from(context)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = inflater.inflate(R.layout.item_font_picker, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.fontPickerView.typeface = fontPickers[position]
    }

    override fun getItemCount(): Int {
        return fontPickers.size
    }

    fun setOnColorPickerClickListener(onColorPickerClickListener: OnColorPickerClickListener?) {
        this.onColorPickerClickListener = onColorPickerClickListener
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        var fontPickerView: TextView = itemView.findViewById(R.id.tv_color_picker)

        init {
            itemView.setOnClickListener {
                if (onColorPickerClickListener != null) onColorPickerClickListener!!.onFontPickerClickListener(
                    fontPickers[adapterPosition]
                )
            }
        }
    }

    interface OnColorPickerClickListener {
        fun onFontPickerClickListener(typeface: Typeface)
    }

    companion object {
        fun getFontIcon(context: Context): List<Typeface> {
            val fontPickerColors = ArrayList<Typeface>()
            ResourcesCompat.getFont(
                context,
                R.font.roboto_regular
            )
                ?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.cormorant_medium
            )
                ?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.times_new_roman_bold
            )?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.montserrat_bold
            )
                ?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.oswald_regular
            )
                ?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.bitter_regular
            )
                ?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.caveat_regular
            )
                ?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.alegreya_medium_italic
            )?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(
                context,
                R.font.badscript_regular
            )?.let { fontPickerColors.add(it) }
            return fontPickerColors
        }

        fun getStringStyle(index: Int): String {
            return when (index) {
                0 -> "roboto_regular"
                1 -> "cormorant_medium"
                2 -> "times_new_roman_bold"
                3 -> "montserrat_bold"
                4 -> "oswald_regular"
                5 -> "bitter_regular"
                6 -> "caveat_regular"
                7 -> "alegreya_medium_italic"
                8 -> "badscript_regular"
                else -> "roboto_regular"
            }
        }

        fun getIndexStyle(value: String): Int {
            return when (value) {
                "roboto_regular" -> 0
                "cormorant_medium" -> 1
                "times_new_roman_bold" -> 2
                "montserrat_bold" -> 3
                "oswald_regular" -> 4
                "bitter_regular" -> 5
                "caveat_regular" -> 6
                "alegreya_medium_italic" -> 7
                "badscript_regular" -> 8
                else -> 0
            }
        }
    }

    init {
        inflater = LayoutInflater.from(context)
        this.fontPickers = pickerFonts
    }
}