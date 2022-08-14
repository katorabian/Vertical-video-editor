package com.katorabian.editor.core.presentation.component.photoEditor

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.res.ResourcesCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.katorabian.editor.R
import java.util.ArrayList

class FontPickerAdapter internal constructor(
    private var context: Context,
    pickerFonts: List<Typeface>,
) : RecyclerView.Adapter<FontPickerAdapter.ViewHolder>() {
    private var inflater: LayoutInflater
    private val fontPickers: List<Typeface>
    private var onColorPickerClickListener: OnColorPickerClickListener? = null

    internal constructor(context: Context) : this(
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
            ResourcesCompat.getFont(context, R.font.alegreya_italic)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.badscript_regular)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.bitter_italic)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.caveat)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.cormorant_italic)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.montserrat_italic)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.oswald)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.roboto_medium)?.let { fontPickerColors.add(it) }
            ResourcesCompat.getFont(context, R.font.times_new_roman_italicmt)?.let { fontPickerColors.add(it) }
            return fontPickerColors
        }
    }

    init {
        inflater = LayoutInflater.from(context)
        this.fontPickers = pickerFonts
    }
}