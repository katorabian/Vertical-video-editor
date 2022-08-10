package com.katorabian.editor.core.presentation.component.photoEditor

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.katorabian.editor.R

class TextColorPickerAdapter internal constructor(
    private var context: Context,
    colorPickerColors: List<Int>,
    colorPickerBackgrounds: List<Drawable>
) : RecyclerView.Adapter<TextColorPickerAdapter.ViewHolder>() {
    private var inflater: LayoutInflater
    private var colorPickerColors: List<Int>
    private var colorPickerBackgrounds: List<Drawable>
    private val colorPickerColorsGeneral: List<Int>
    private val colorPickerBackgroundsGeneral: List<Drawable>
    private var onColorPickerClickListener: OnColorPickerClickListener? = null

    init {
        inflater = LayoutInflater.from(context)
        this.colorPickerColors = colorPickerColors
        this.colorPickerBackgrounds = colorPickerBackgrounds
        this.colorPickerColorsGeneral = colorPickerColors
        this.colorPickerBackgroundsGeneral = colorPickerBackgrounds
    }

    constructor(context: Context) : this(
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
        val color = colorPickerColors[position]
        val drawable = if (color == Color.TRANSPARENT)
            AppCompatResources.getDrawable(
                holder.itemView.context,
                R.drawable.ic_color_picker_0_v2
            )
        else
            ColorDrawable(colorPickerColors[position])

        Glide
            .with(holder.itemView.context)
            .load(drawable)
            .transform(
                RoundedCorners(
                    context.resources.getDimension(R.dimen.image_picker_item)
                        .toInt()
                )
            )
            .into(holder.colorPickerView)
    }

    override fun getItemCount(): Int {
        return colorPickerColors.size
    }

    fun setOnColorPickerClickListener(
        purpose: Purpose,
        onColorPickerClickListener: OnColorPickerClickListener?
    ) {
        this.onColorPickerClickListener = onColorPickerClickListener
        when (purpose) {
            Purpose.BACKGROUND -> {
                colorPickerColors = colorPickerColorsGeneral
                colorPickerBackgrounds = colorPickerBackgroundsGeneral
            }

            Purpose.FONT -> {
                colorPickerColors = colorPickerColorsGeneral.let { it.minus(it.first()) }
                colorPickerBackgrounds = colorPickerBackgroundsGeneral.let { it.minus(it.first()) }
            }
        }
        notifyDataSetChanged()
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
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_0
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_1
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_2
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_3
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_4
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_5
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_6
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_7
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_8
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_9
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_10
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_11
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_12
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_13
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_14
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_15
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_16
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_17
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_18
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_19
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_20
                )
            )
            colorPickerColors.add(
                ContextCompat.getColor(
                    (context),
                    R.color.se_color_picker_21
                )
            )
            return colorPickerColors
        }

        private val defaultColorBackground = mutableListOf<Drawable>()
        fun getDefaultColorBackground(context: Context): List<Drawable> {
            if (defaultColorBackground.isNotEmpty()) return defaultColorBackground
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_0
            )?.let { defaultColorBackground.add(it) } //create mosaic ic
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_1
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_2
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_3
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_4
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_5
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_6
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_7
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_8
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_9
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_10
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_11
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_12
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_13
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_14
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_15
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_16
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_17
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_18
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_19
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_20
            )?.let { defaultColorBackground.add(it) }
            ContextCompat.getDrawable(
                context,
                R.drawable.color_picker_21
            )?.let { defaultColorBackground.add(it) }
            return defaultColorBackground
        }
    }

    enum class Purpose {
        FONT, BACKGROUND
    }
}