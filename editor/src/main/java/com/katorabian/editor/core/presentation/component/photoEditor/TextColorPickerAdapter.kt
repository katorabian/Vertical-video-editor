package com.katorabian.editor.core.presentation.component.photoEditor

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.katorabian.editor.R
import java.util.ArrayList

class TextColorPickerAdapter internal constructor(
    private var context: Context,
    colorPickerColors: List<Int>,
    colorPickerBackgrounds: List<Drawable>
) : RecyclerView.Adapter<TextColorPickerAdapter.ViewHolder>() {
    private var inflater: LayoutInflater
    private val colorPickerColors: List<Int>
    private val colorPickerBackgrounds: List<Drawable>
    private var onColorPickerClickListener: OnColorPickerClickListener? = null

    internal constructor(context: Context) : this(
        context,
        getDefaultColors(context),
        getDefaultColorBackground(context)
    ) {
        this.context = context
        inflater = LayoutInflater.from(context)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = inflater.inflate(R.layout.item_color_picker, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        Glide
            .with(holder.itemView.context)
            .load(ColorDrawable(colorPickerColors[position]))
            .transform(
                RoundedCorners(
                    context.resources.getDimension(R.dimen.image_picker_item).toInt()
                )
            )
            .into(holder.colorPickerView)
    }

    override fun getItemCount(): Int {
        return colorPickerColors.size
    }

    fun setOnColorPickerClickListener(onColorPickerClickListener: OnColorPickerClickListener?) {
        this.onColorPickerClickListener = onColorPickerClickListener
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        var colorPickerView: ImageView = itemView.findViewById(R.id.iv_color_picker)

        init {
            itemView.setOnClickListener {
                if (onColorPickerClickListener != null) onColorPickerClickListener!!.onColorPickerClickListener(
                    colorPickerColors[adapterPosition], colorPickerBackgrounds[adapterPosition]
                )
            }
        }
    }

    interface OnColorPickerClickListener {
        fun onColorPickerClickListener(colorCode: Int, colorBg: Drawable)
    }

    companion object {
        fun getDefaultColors(context: Context): List<Int> {
            val colorPickerColors = ArrayList<Int>()
            colorPickerColors.add(ContextCompat.getColor((context), R.color.blue_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.brown_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.green_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.orange_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.red_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.black))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.red_orange_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.sky_blue_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.violet_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.white))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.yellow_color_picker))
            colorPickerColors.add(ContextCompat.getColor((context), R.color.yellow_green_color_picker))
            return colorPickerColors
        }

        fun getDefaultColorBackground(context: Context): List<Drawable> {
            val colorPickerColors = ArrayList<Drawable>()
            ContextCompat.getDrawable(context, R.drawable.color_picker_blue)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_brown)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_green)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_orange)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_red)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_black)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_red_orange)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_sky_blue)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_violet)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_white)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_yellow)?.let { colorPickerColors.add(it) }
            ContextCompat.getDrawable(context, R.drawable.color_picker_yellow_green)?.let { colorPickerColors.add(it) }
            return colorPickerColors
        }
    }

    init {
        inflater = LayoutInflater.from(context)
        this.colorPickerColors = colorPickerColors
        this.colorPickerBackgrounds = colorPickerBackgrounds
    }
}