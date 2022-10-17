package com.katorabian.editor.core.presentation.component.vertical_seek_bar

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min


class VerticalSeekBar : com.google.android.material.slider.Slider {
    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(
        context,
        attrs,
        defStyle
    )

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(h, w, oldh, oldw)
    }

    @Synchronized
    override fun setValue(progress: Float) // it is necessary for calling setProgress on click of a button
    {
        var tempValue = progress
        tempValue = min(tempValue, valueTo)
        tempValue = max(valueFrom, tempValue)
        super.setValue(tempValue)
        onSizeChanged(width, height, 0, 0)
    }

    @Synchronized
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(heightMeasureSpec, widthMeasureSpec)
        setMeasuredDimension(measuredHeight, measuredWidth)
    }

    override fun onDraw(c: Canvas) {
        c.rotate(-90f)
        c.translate(-height.toFloat(), 0f)
        super.onDraw(c)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) {
            return false
        }
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                var tempValue = valueTo - (valueTo * event.y / height) + valueFrom

                if (stepSize != 0f) {
                    val step = tempValue % stepSize
                    if (step != 0f)
                        tempValue = if (step / stepSize < 0.5f)
                            floor(tempValue / stepSize) * stepSize
                        else
                            ceil(tempValue / stepSize) * stepSize
                }

                tempValue = min(tempValue, valueTo)
                tempValue = max(valueFrom, tempValue)

                value = tempValue
                onSizeChanged(width, height, 0, 0)
            }

            MotionEvent.ACTION_CANCEL -> {}
        }
        return true
    }
}