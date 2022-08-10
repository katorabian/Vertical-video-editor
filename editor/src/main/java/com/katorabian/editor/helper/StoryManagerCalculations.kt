package com.katorabian.editor.helper

import android.content.Intent
import com.katorabian.editor.base.EMPTY_STRING
import com.katorabian.editor.base.ZERO
import com.katorabian.editor.base.ZERO_FLOAT
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sqrt

internal class StoryManagerCalculations {

    var rootViewWidth: Int = ZERO
        private set
    var rootViewHeight: Int = ZERO
        private set
    private var videoXcenter: Float = ZERO_FLOAT
    private var videoYcenter: Float = ZERO_FLOAT
    private var videoViewWidth: Float = ZERO_FLOAT
    private var videoViewHeight: Float = ZERO_FLOAT
    var mediaWidth: Int = ZERO
        private set
    var mediaHeight: Int = ZERO
        private set
    private var videoScale: Float = ONE_FLOAT
    private var averageColor: Int = ZERO

    fun extractValues(intent: Intent) {
        intent.run {
            rootViewWidth = getIntExtra(ROOT_VIEW_WIDTH, ZERO) //0
            rootViewHeight = getIntExtra(ROOT_VIEW_HEIGHT, ZERO) //0
            videoXcenter = getFloatExtra(VIDEO_X_COORD, ZERO_FLOAT) //0F
            videoYcenter = getFloatExtra(VIDEO_Y_COORD, ZERO_FLOAT) //0F
            videoViewWidth = getFloatExtra(VIDEO_VIEW_WIDTH, ZERO_FLOAT) //0F
            videoViewHeight = getFloatExtra(VIDEO_VIEW_HEIGHT, ZERO_FLOAT) //0F
            mediaWidth = getIntExtra(MEDIA_WIDTH, ZERO) //0
            mediaHeight = getIntExtra(MEDIA_HEIGHT, ZERO) //0
            videoScale = getFloatExtra(VIDEO_SCALE, ONE_FLOAT) //0F
            averageColor = getIntExtra(DOMINANT_COLOR, ZERO) //0
        }
    }

    val averageColorString: String
        get() = String
            .format(HEXA_FORMAT_PATTERN, 0xFFFFFF and averageColor)
            .replace(HASH_SYM, EMPTY_STRING)
            .lowercase()

    val mediaRatio: Float by lazy { mediaWidth.toFloat() / mediaHeight }
    val videoViewRatio: Float by lazy { videoViewWidth / videoViewHeight }

    /** Corrected media file size */
    val corrMediaWidth: Int by lazy {
        if (mediaRatio > videoViewRatio) {
            val corrected = ceil(mediaWidth.toFloat() / mediaRatio * videoViewRatio).toInt()
            minOf(mediaWidth, corrected)
        } else mediaWidth
    }

    val corrMediaHeight: Int by lazy {
        if (mediaRatio < videoViewRatio) {
            val corrected = ceil(mediaHeight.toFloat() / mediaRatio * videoViewRatio).toInt()
            minOf(mediaHeight, corrected)
        } else
            mediaHeight
    }

    /** Append zoomed factor of videoView */
    val scaledWidth: Float by lazy {
        val result = videoViewWidth * videoScale
        val evenResult = result - result % EVEN_DIVIDER
        evenResult
    }
    val scaledHeight: Float by lazy {
        val result = scaledWidth / corrMediaWidth.toFloat() * corrMediaHeight
        val evenResult = result - result % EVEN_DIVIDER
        evenResult
    }

    //вычисление гипотенузы сырца по пифагору
    //зачем это нужно:
    //в ffmpeg мной не обнаружено формул для размещения чего либо за границей экрана
    //а уж поверьте, я искал
    //поэтому мы создаём квадратное фоновое видео, со стороной равной диагональни изначального видоса.
    //вставляем сырец в квадрат и мы можем вертеть наш видос по часовой и против часовой
    //а затем просто обрезать его стороны
    val squareSide by lazy {
        sqrt(
            (scaledWidth.toDouble()).pow(TWO_DOUBLE) +
                    (scaledHeight.toDouble()).pow(TWO_DOUBLE)
        ).toFloat()
    }

    private val squareLeftCoord by lazy { videoXcenter - squareSide / TWO }
    private val squareRightCoord by lazy { videoXcenter + squareSide / TWO }
    private val squareTopCoord by lazy { videoYcenter - squareSide / TWO }
    private val squareBottomCoord by lazy { (videoYcenter + squareSide / TWO) }

    val sqrMostLeftPoint by lazy { if (squareLeftCoord < COORD_AXIS_MIN) ZERO_FLOAT else squareLeftCoord }
    val newSrcWidth by lazy {
        //выходит за границы экрана по горизонтали
        if (squareLeftCoord < COORD_AXIS_MIN && squareRightCoord > rootViewWidth) {
            rootViewWidth.toFloat()
            //выходит за левую границу
        } else if (squareLeftCoord < COORD_AXIS_MIN) {
            squareRightCoord
            //выходит за правую границу
        } else if (squareRightCoord > rootViewWidth) {
            rootViewWidth.toFloat() - squareLeftCoord
            //в рамках экрана
        } else {
            squareRightCoord - squareLeftCoord
        }
    }

    val sqrMostTopPoint by lazy { if (squareTopCoord < COORD_AXIS_MIN) ZERO_FLOAT else squareTopCoord }
    val newSrcHeight by lazy {
        //выходит за границы экрана по горизонтали
        if (squareTopCoord < COORD_AXIS_MIN && squareBottomCoord > rootViewHeight) {
            rootViewHeight.toFloat()
            //выходит за верхнюю границу
        } else if (squareTopCoord < COORD_AXIS_MIN) {
            squareBottomCoord
            //выходит за нижнюю границу
        } else if (squareBottomCoord > rootViewHeight) {
            rootViewHeight.toFloat() - squareTopCoord
            //в рамках экрана
        } else {
            squareBottomCoord - squareTopCoord
        }
    }

    val cropXfrom by lazy { sqrMostLeftPoint - squareLeftCoord }
    val cropYfrom by lazy { sqrMostTopPoint - squareTopCoord }

    companion object {
        private const val HEXA_FORMAT_PATTERN = "#%06X"
        private const val HASH_SYM = "#"
    }
}