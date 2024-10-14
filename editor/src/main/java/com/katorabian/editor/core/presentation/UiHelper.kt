package com.katorabian.editor.core.presentation

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.text.*
import android.text.method.MovementMethod
import android.text.style.TextAppearanceSpan
import android.text.style.UnderlineSpan
import android.view.*
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.DimenRes
import androidx.annotation.DrawableRes
import androidx.core.animation.doOnEnd
import androidx.core.animation.doOnStart
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.marginLeft
import androidx.core.view.marginRight
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.FragmentTransaction
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.katorabian.editor.common.extensions.addBitmapListener
import com.katorabian.editor.common.extensions.addDrawableListener
import com.katorabian.base.BASE_URL
import com.katorabian.base.BASE_URL_EVENT
import com.katorabian.base.BASE_URL_POST
import com.katorabian.base.COLOR_INT_TRANSPARENT
import com.katorabian.base.COMMA
import com.katorabian.base.EMPTY_STRING
import com.katorabian.base.MIMETYPE_TEXT_PLAIN
import com.katorabian.base.ONE
import com.katorabian.base.ONE_FLOAT
import com.katorabian.base.SPACE
import com.katorabian.base.URL_SUFFIX_COVER
import com.katorabian.base.ZERO
import com.katorabian.base.ZERO_FLOAT
import com.katorabian.base.ZERO_LONG
import com.katorabian.editor.core.TAG
import com.katorabian.editor.core.helpers.PathUtil
import com.katorabian.editor.core.helpers.StaticHelpers.Companion.valueAnimator
import com.katorabian.editor.core.presentation.component.NonScrollingTextView
import com.katorabian.editor.core.presentation.component.spanHelper.LinkClickHandler
import com.katorabian.editor.core.presentation.component.spanHelper.LinkTouchMovementMethod
import com.katorabian.editor.core.presentation.component.spanHelper.TouchableSpan
import com.katorabian.editor.core.utils.other.Logger.loge
import com.katorabian.editor.core.utils.ui.backgroundColor
import com.katorabian.editor.model.annotations.UsingViewTag
import com.katorabian.editor.model.model.ShareType
import jp.wasabeef.blurry.Blurry
import timber.log.Timber
import kotlin.math.abs
import com.katorabian.editor.core.R as CoreR


object UiHelper {

    fun FragmentTransaction.setPrettyAnimations() = setCustomAnimations(
        CoreR.anim.enter, CoreR.anim.exit, CoreR.anim.pop_enter, CoreR.anim.pop_exit
    )

    fun View.advCheckVisible(_visibility: Boolean?) {
        if (_visibility == true && visibility != View.VISIBLE) visibility = View.VISIBLE
        else if (_visibility == false && visibility != View.INVISIBLE) visibility = View.INVISIBLE
        else if (_visibility == null && visibility != View.GONE) visibility = View.GONE
    }

    fun View.advVisible(_visibility: Boolean?) {
        visibility = if (_visibility == true) View.VISIBLE
        else if (_visibility == false) View.INVISIBLE
        else View.GONE
    }

    fun View.animateVisible(visibility: Boolean, durationToVis: Long, durationToInvis: Long) {
        val alphaInResult = if (visibility) ONE_FLOAT else ZERO_FLOAT
        val noNeed = visibility == isVisible && alpha == alphaInResult
        if (noNeed) return

        val noNeedToAnim =
            visibility && durationToVis == ZERO_LONG || // мнговенная видимость
                    !visibility && durationToInvis == ZERO_LONG // мнгновенный инвиз

        if (noNeedToAnim) {
            isVisible = visibility
            return
        }

        val animator = valueAnimator(
            from = alpha, to = alphaInResult,
            duration = if (visibility) durationToVis else durationToInvis
        ) { value ->
            alpha = value
        }.apply {
            doOnEnd {
                if (!visibility) isVisible = false
            }
            doOnStart {
                if (visibility) isVisible = true
            }
        }
        animator.start()
    }

    fun View.animateVisible(visibility: Boolean, duration: Long) =
        animateVisible(visibility, duration, duration)

    fun View.advAlphaVisible(_visibility: Boolean) {
        alpha = if (_visibility) ONE_FLOAT else ZERO_FLOAT
    }

    fun View.advClickable(activate: Boolean) {
        isClickable = activate
        isFocusable = activate
    }

    fun ImageView.loadPicWithBaseUrl(
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        onError: (ImageView.() -> Unit)? = null,
        cornersRadius: Int = ZERO,
        cacheStrategy: DiskCacheStrategy = DiskCacheStrategy.ALL
    ) = loadPicWithBaseUrl(null, url, placeHolderId, onError, cornersRadius, cacheStrategy)

    fun ImageView.loadPicWithBaseUrlRound(
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        onError: (ImageView.() -> Unit)? = null,
        @DimenRes cornersRadius: Int,
        cacheStrategy: DiskCacheStrategy = DiskCacheStrategy.ALL
    ) = loadPicWithBaseUrl(
        null,
        url,
        placeHolderId,
        onError,
        resources.getDimension(cornersRadius).toInt(),
        cacheStrategy
    )

    fun <F : Activity> ImageView.loadPicWithBaseUrl(
        fragment: F? = null,
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        onError: (ImageView.() -> Unit)? = null,
        cornersRadius: Int = ZERO,
        cacheStrategy: DiskCacheStrategy = DiskCacheStrategy.ALL
    ) {
        var glideBuilder =
            Glide.with(fragment ?: context)
                .load(url.toString())
                .diskCacheStrategy(cacheStrategy)
                .addDrawableListener(onFailure = {
                    loge(TAG, "Glide loading exception.\nContext: $fragment\nPicUrl: $url")
                    onError?.invoke(this@loadPicWithBaseUrl)
                })


        if (cornersRadius != ZERO) {
            glideBuilder = glideBuilder.transform(RoundedCorners(cornersRadius))
        }

        placeHolderId?.let {
            glideBuilder = glideBuilder.placeholder(placeHolderId)
        }
        glideBuilder.into(this)
    }

    fun ImageView.loadPicWithBaseUrlWithHandling(
        url: String,
        onSuccess: ImageView.(Drawable?) -> Unit,
        onError: ImageView.() -> Unit,
        @DrawableRes placeHolderId: Int? = null,
        cacheStrategy: DiskCacheStrategy = DiskCacheStrategy.ALL
    ) {
        var builder = Glide.with(context).load(url).diskCacheStrategy(cacheStrategy)
            .listener(object : RequestListener<Drawable> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Drawable>?,
                    isFirstResource: Boolean
                ): Boolean {
                    Timber.tag(TAG).d(
                        "Glide loading exception." +
                                "\n" + "Context: " + context +
                                "\n" + "PicUrl: " + url
                    )
                    onError.invoke(this@loadPicWithBaseUrlWithHandling)
                    return false
                }

                override fun onResourceReady(
                    resource: Drawable?,
                    model: Any?,
                    target: Target<Drawable>?,
                    dataSource: DataSource?,
                    isFirstResource: Boolean
                ): Boolean {
                    onSuccess.invoke(this@loadPicWithBaseUrlWithHandling, resource)
                    return false
                }

            })
        placeHolderId?.let {
            builder = builder.placeholder(placeHolderId)
        }
        builder.into(this@loadPicWithBaseUrlWithHandling)
    }

    fun <F : Activity> ImageView.loadPicWithBaseUrl2(
        fragment: F? = null,
        url: String?,
        @DrawableRes placeHolderId: Int? = null,
        @DrawableRes errorPlaceHolderId: Int? = null,
    ) {
        val glideBuilder = Glide.with(fragment ?: context).load(url.toString())

        placeHolderId?.let {
            glideBuilder.placeholder(placeHolderId)
        }
        errorPlaceHolderId?.let {
            glideBuilder.error(errorPlaceHolderId)
        }
        glideBuilder.into(this)
    }

    fun ImageView.loadVideoPicAtMs(url: String?, seek: Long) {
        val interval: Long = seek * 1000
        val options: RequestOptions = RequestOptions().frame(interval)
        Glide.with(this)
            .load(url)
            .apply(options)
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .into(this)
    }

    fun ImageView.loadVideoPicAtMsWithBg(
        url: String?, seek: Long,
        bgImageView: ImageView
    ) {
        val interval: Long = seek * 1000
        val options: RequestOptions = RequestOptions().frame(interval)
        Glide.with(context).asBitmap().load(url).apply(options)
            .addListener(object : RequestListener<Bitmap?> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Bitmap?>?,
                    isFirstResource: Boolean
                ): Boolean {
                    bgImageView.post {
                        Glide.with(bgImageView.context)
                            .load(ColorDrawable(bgImageView.backgroundColor()))
                            .into(bgImageView)
                    }
                    return false
                }

                override fun onResourceReady(
                    resource: Bitmap?,
                    model: Any?,
                    target: Target<Bitmap?>?,
                    dataSource: DataSource?,
                    isFirstResource: Boolean
                ): Boolean {
                    resource?.let {
                        Glide.with(context).load(it).into(this@loadVideoPicAtMsWithBg)
                        Blurry.with(bgImageView.context).from(it).into(bgImageView)
                    }
                    return false
                }
            }).preload()
    }

    @UsingViewTag("Overrides views tag")
    fun loadPics(
        mainIv: ImageView,
        bgIv: ImageView,
        imageUrl: String?,
        onSuccess: () -> Unit = {},
    ) {
        @ColorInt val transparent = COLOR_INT_TRANSPARENT
        val transpHolder = ColorDrawable(transparent)
        val featureStart = System.currentTimeMillis()
        mainIv.setTag(CoreR.id.glide_helper_time_start, featureStart)
        bgIv.setTag(CoreR.id.glide_helper_time_start, featureStart)
        mainIv.setImageDrawable(transpHolder)
        bgIv.setImageDrawable(transpHolder)


        Glide.with(bgIv.context).asBitmap().load(imageUrl)
            .addBitmapListener(onSuccess = { resource, source ->
                resource?.let {
                    //если пикча берется из инета
                    val fromStorage = source != DataSource.REMOTE
                    //мы юзаем скрытие
                    if (!fromStorage) bgIv.alpha = ZERO_FLOAT

                    Blurry.with(bgIv.context).from(it).into(bgIv)
                    //и анимацию появления
                    if (!fromStorage) bgIv.startAnimateAlphaVis(150) {
                        val lastStart = bgIv.getTag(CoreR.id.glide_helper_time_start) as Long
                        lastStart > featureStart
                    }
                }

                Glide.with(mainIv.context).load(imageUrl?.removeSuffix(URL_SUFFIX_COVER))
                    .addDrawableListener(onSuccess = { _, _ ->
                        val lastStart = mainIv.getTag(CoreR.id.glide_helper_time_start) as Long
                        if (lastStart <= featureStart) {
                            onSuccess()
                        }
                    }).into(mainIv)
            }, onFailure = {
                val fullLink = imageUrl?.removeSuffix(URL_SUFFIX_COVER)
                if (fullLink != imageUrl) {
                    bgIv.post {
                        if (!fullLink.equals(imageUrl)) loadPics(mainIv, bgIv, fullLink, onSuccess)
                    }
                }
            }).preload()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun View.setOnControllerListener(
        actionDown: () -> Unit,
        actionSwipeDown: () -> Unit,
        actionLeft: () -> Unit,
        actionRight: () -> Unit,
        actionUp: () -> Unit,
        generalAdditional: (() -> Unit)? = null
    ) {
        var downX = ZERO_FLOAT
        var upX = ZERO_FLOAT
        var downY = ZERO_FLOAT
        var upY = ZERO_FLOAT
        val swipeMinDistance = 40f
        var time = System.currentTimeMillis()
        setOnTouchListener { v, event ->
            generalAdditional?.invoke()
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    time = System.currentTimeMillis()
                    actionDown()
                    return@setOnTouchListener false
                }

                MotionEvent.ACTION_UP -> {
                    upX = event.x
                    upY = event.y

                    val deltaX: Float = downX - upX
                    val deltaY: Float = downY - upY
                    if (deltaY < ZERO && abs(deltaY) > swipeMinDistance) {
                        actionSwipeDown()
                        return@setOnTouchListener true
                    }
                    if (System.currentTimeMillis() - time < 200) {
                        if (upX / v.width < 0.5) {
                            actionLeft()
                            return@setOnTouchListener true
                        } else {
                            actionRight()
                            return@setOnTouchListener true
                        }
                    } else {
                        actionUp()
                        return@setOnTouchListener true
                    }
                }

                MotionEvent.ACTION_CANCEL -> {
                    upX = event.x
                    upY = event.y

                    val deltaX: Float = downX - upX
                    val deltaY: Float = downY - upY
                    if (deltaY < ZERO && abs(deltaY) > swipeMinDistance) {
                        actionSwipeDown()
                        return@setOnTouchListener true
                    }
                }
            }
            false
        }
    }

    fun View.disableFocus() {
        isEnabled = false
        isEnabled = true
    }

    fun CharSequence.indexesOf(pattern: Regex): List<Pair<Int, Int>> =
        pattern.findAll(this).map { Pair(it.range.first, it.range.last) }.toList()

    fun NonScrollingTextView.setActionExpandableCollapsed(
        description: String,
        maxLine: Int,
        linkClickHandler: LinkClickHandler
    ) {
        var needAddMore: Boolean
        var sumLength = EMPTY_STRING
        val textViewLineWidth = context.resources.displayMetrics.widthPixels -
                paddingLeft - paddingRight - marginLeft - marginRight
        val staticLayout = StaticLayout.Builder
            .obtain(description, ZERO, description.length, paint, textViewLineWidth)
            .setIncludePad(false)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
            .build()
        if (staticLayout.lineCount > maxLine) {
            isEnabled = true
            val sumOfLw = (ZERO until maxLine).sumOf { staticLayout.getLineWidth(it).toInt() }
            val secondLineWidth = staticLayout.getLineWidth(ONE).toInt()
            val maxLineWidth = staticLayout.getLineWidth(maxLine - ONE)
            val getLineEnd = staticLayout.getLineEnd(maxLine - ONE)
            val expandAction = context.getString(CoreR.string.post_description_more)
            val hideAction = context.getString(CoreR.string.post_description_hide)
            val ellipsis = context.getString(CoreR.string.ellipsis)
            val ellipsisWidth = paint.measureText(context.getString(CoreR.string.ellipsis))
            val expandActionWidth = paint.measureText(expandAction)
            val joinText = "$ellipsis$expandAction"
            val joinWidth = ellipsisWidth + expandActionWidth
            val truncatedTextWidth =
                if (secondLineWidth < textViewLineWidth - expandActionWidth - ellipsisWidth) {
                    sumOfLw.toFloat() + ellipsisWidth
                } else {
                    sumOfLw.toFloat() - expandAction.length - ellipsisWidth
                }

            val sentence =
                if (maxLineWidth + joinWidth >= maxLineWidth) {
                    var startSentence = description.substring(ZERO, getLineEnd).trim()
                    var lastWord = startSentence.substring(startSentence.lastIndexOf(SPACE) + ONE)
                    sumLength += lastWord
                    startSentence = startSentence.removeSuffix(lastWord)
                    while (sumLength.length <= joinText.length && maxLineWidth + expandActionWidth + ellipsisWidth >= maxLineWidth) {
                        startSentence = startSentence.trimEnd(' ')
                        lastWord = startSentence.substring(startSentence.lastIndexOf(SPACE) + ONE)
                        startSentence = startSentence.removeSuffix(lastWord)
                        sumLength += lastWord
                        startSentence = startSentence.trimEnd(' ')
                    }
                    startSentence = startSentence.trimEnd(' ')
                    startSentence += joinText
                    needAddMore = false
                    startSentence
                } else {
                    needAddMore = true
                    description
                }
            val truncatedText = TextUtils.ellipsize(
                sentence,
                paint,
                truncatedTextWidth,
                TextUtils.TruncateAt.END
            )
            val cleanTruncatedtext = truncatedText.removeSuffix("\n$ellipsis")
            val cleanMoreTruncatedtext = cleanTruncatedtext.removeSuffix(ellipsis)
            val hideText = SpannableStringBuilder()
                .append(description)
                .append(ellipsis)
                .append(hideAction)
                .also {
                    it.setSpan(
                        TextAppearanceSpan(
                            context,
                            CoreR.style.Component_editor_Redesign_Span_PostDesc_MoreAndHide
                        ),
                        it.length - hideAction.length, it.length,
                        Spannable.SPAN_INCLUSIVE_EXCLUSIVE
                    )
                }
            val finalDisplayedText = SpannableStringBuilder()
                .append(cleanMoreTruncatedtext).apply {
                    if (needAddMore) {
                        append(joinText)
                    }
                }
                .also {
                    it.setSpan(
                        TextAppearanceSpan(
                            context,
                            CoreR.style.Component_editor_Redesign_Span_PostDesc_MoreAndHide
                        ),
                        it.length - expandAction.length, it.length,
                        Spannable.SPAN_INCLUSIVE_EXCLUSIVE
                    )
                }
            var isHideTextVisible = true
            fun toggleText() {
                if (isHideTextVisible) {
                    text = hideText
                    isHideTextVisible = false
                    setText(hideText, TextView.BufferType.SPANNABLE)
                    addLinksHandling(linkClickHandler, handleHyperlinks = true)
                } else {
                    isHideTextVisible = true
                    text = description
                    setText(finalDisplayedText, TextView.BufferType.SPANNABLE)
                    addLinksHandling(linkClickHandler, handleHyperlinks = true)
                }
            }

            this.setOnClickListener {
                toggleText()
            }
            setText(finalDisplayedText, TextView.BufferType.SPANNABLE)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun NonScrollingTextView.addLinksHandling(
        clickHandler: LinkClickHandler,
        handleHashTags: Boolean = true,
        handleNicknames: Boolean = true,
        handleHyperlinks: Boolean = false,
        ellipsize: Boolean = false,
        callback: ((CharSequence) -> Unit)? = null,
        method: MovementMethod = LinkTouchMovementMethod(clickHandler),
        onlyVisibleTextPart: Boolean = true
    ) = addLinksHandling(
        clickHandler,
        context.getColor(CoreR.color.hashtag_color),
        Color.WHITE,
        context.getColor(CoreR.color.bt_dark_colorless),
        handleHashTags,
        handleNicknames,
        handleHyperlinks,
        ellipsize,
        callback,
        method,
        onlyVisibleTextPart
    )

    private const val EMOJI_RANGES =
        "(?:[\uD83C\uDF00-\uD83D\uDDFF]|[\uD83E\uDD00-\uD83E\uDDFF]|[\uD83D\uDE00-\uD83D\uDE4F]|[\uD83D\uDE80-\uD83D\uDEFF]|[\u2600-\u26FF]\uFE0F?|[\u2700-\u27BF]\uFE0F?|\u24C2\uFE0F?|[\uD83C\uDDE6-\uD83C\uDDFF]{1,2}|[\uD83C\uDD70\uD83C\uDD71\uD83C\uDD7E\uD83C\uDD7F\uD83C\uDD8E\uD83C\uDD91-\uD83C\uDD9A]\uFE0F?|[\u0023\u002A\u0030-\u0039]\uFE0F?\u20E3|[\u2194-\u2199\u21A9-\u21AA]\uFE0F?|[\u2B05-\u2B07\u2B1B\u2B1C\u2B50\u2B55]\uFE0F?|[\u2934\u2935]\uFE0F?|[\u3030\u303D]\uFE0F?|[\u3297\u3299]\uFE0F?|[\uD83C\uDE01\uD83C\uDE02\uD83C\uDE1A\uD83C\uDE2F\uD83C\uDE32-\uD83C\uDE3A\uD83C\uDE50\uD83C\uDE51]\uFE0F?|[\u203C\u2049]\uFE0F?|[\u25AA\u25AB\u25B6\u25C0\u25FB-\u25FE]\uFE0F?|[\u00A9\u00AE]\uFE0F?|[\u2122\u2139]\uFE0F?|\uD83C\uDC04\uFE0F?|\uD83C\uDCCF\uFE0F?|[\u231A\u231B\u2328\u23CF\u23E9-\u23F3\u23F8-\u23FA]\uFE0F?)"

    @SuppressLint("ClickableViewAccessibility")
    fun NonScrollingTextView.addLinksHandling(
        clickHandler: LinkClickHandler,
        normalTextColor: Int,
        pressedTextColor: Int,
        pressedBackgroundColor: Int,
        handleHashTags: Boolean = true,
        handleNicknames: Boolean = true,
        handleHyperlinks: Boolean = false,
        ellipsize: Boolean = false,
        callback: ((CharSequence) -> Unit)? = null,
        linkMovementMethod: MovementMethod = LinkTouchMovementMethod(clickHandler),
        onlyVisibleTextPart: Boolean = true
    ) {
        post {
            val textToHandle = if (onlyVisibleTextPart) {
                kotlin.runCatching {
                    getVisibleText()
                }.getOrDefault(text)
            } else text

            val builder = textToHandle.trim().let {
                val visibleTextTrimmed = it.toString().trimEnd('…')

                val moddedAndRawAreEquals =
                    visibleTextTrimmed.intern() == textToHandle.toString().trim().intern()

                val shouldEllipsize = !moddedAndRawAreEquals && ellipsize && !it.endsWith('…')

                if (shouldEllipsize) SpannableStringBuilder().append(it).append('…')
                else it
            }

            val span = Spannable.Factory.getInstance().newSpannable(builder)

            if (handleHashTags) {
                builder.indexesOf(
                    "#[\\p{L}\\d_]+[.'’`‘-]?[\\p{L}\\d_]*".toRegex()
                ).forEach {
                    span.setSpan(
                        TouchableSpan(
                            normalTextColor, pressedTextColor, pressedBackgroundColor
                        ), it.first, it.second + ONE, Spanned.SPAN_INCLUSIVE_INCLUSIVE
                    )
                }
            }
            if (handleNicknames) {
                builder.indexesOf(
                    "@[${EMOJI_RANGES}\\p{L}\\d_]+[.'’`‘-]?[${EMOJI_RANGES}\\p{L}\\d_]*".toRegex()
                ).doNotHandleEndCommas(builder).forEach {
                    span.setSpan(
                        TouchableSpan(
                            normalTextColor, pressedTextColor, pressedBackgroundColor
                        ), it.first, it.second + ONE, Spanned.SPAN_INCLUSIVE_INCLUSIVE
                    )
                }
            }
            if (handleHyperlinks) {
                val textWithoutEllipsis = builder.split('…')
                textWithoutEllipsis.first().indexesOf(
                    android.util.Patterns.WEB_URL.toRegex()
                ).forEach {
                    span.apply {
                        setSpan(
                            TouchableSpan(
                                normalTextColor, pressedTextColor, pressedBackgroundColor
                            ), it.first, it.second + ONE, Spanned.SPAN_INCLUSIVE_INCLUSIVE
                        )
                        setSpan(
                            UnderlineSpan(),
                            it.first,
                            it.second + ONE,
                            Spanned.SPAN_INCLUSIVE_INCLUSIVE
                        )
                    }
                }
            }

            setText(span, TextView.BufferType.SPANNABLE)
            movementMethod = linkMovementMethod
            callback?.let { cb ->
                doOnLayout {
                    cb.invoke(span)
                }
            }
        }
    }

    //TODO Необходимо написать аналогичный метод для нового descriptionSpanned
    // т.к. в метод выделения линков, теперь попадают и никнеймы (могут преобразоваться в url-ссылки)
    // паттерн прост - запретить выделять линки в строке, раньше первого символа ":",
    // если последовательность не имеет пробелов
    //
    //TODO Что-то вроде text.substringBeforeFirst(':').matches("^\\S+$".toRegex())

    /** Фича - фикс ситуации с обработкой эмоджи из диапазона
     * @param EMOJI_RANGES
     * а именно - вот этой части:
     * @sample [\uD83C\uDDE6-\uD83C\uDDFF]{1,2}
     * которая отвечает за отображение эмоджи флагов
     * каждый символ флага (флаг состоит из 2х символов), содержит на конце запятую
     * из-за чего регулярка начинает впитывать в себя запятые, и обрабатывать их как часть тега */
    fun List<Pair<Int, Int>>.doNotHandleEndCommas(builder: CharSequence): List<Pair<Int, Int>> {
        val resultList = toMutableList()
        return resultList.map { indexes ->
            var newEndIndex = indexes.second
            val rawSubsequence = builder.subSequence(indexes.first, indexes.second + ONE)
            if (rawSubsequence.endsWith(COMMA)) {

                while (builder[newEndIndex].toString() == COMMA) {
                    newEndIndex--
                }
            }
            indexes.copy(second = newEndIndex)
        }
    }

    private fun TextView.getVisibleText(): CharSequence {
        val lastLine = if (maxLines < ONE || maxLines > lineCount) lineCount
        else maxLines

        return if (ellipsize != null && ellipsize == TextUtils.TruncateAt.END) {
            val ellCount = layout.getEllipsisCount(lastLine - ONE)
            if (ellCount > ZERO && length() > ellCount) text.subSequence(
                ZERO,
                text.length - ellCount
            )
            else text
        } else {
            val end = layout.getLineEnd(lastLine - ONE)
            text.subSequence(ZERO, end)
        }
    }

    fun Drawable.toBitmap(): Bitmap? {
        val drawable = this
        if (drawable is BitmapDrawable) {
            if (drawable.bitmap != null) {
                return drawable.bitmap
            }
        }
        val bitmap: Bitmap =
            if (drawable.intrinsicWidth <= ZERO || drawable.intrinsicHeight <= ZERO) {
                Bitmap.createBitmap(
                    ONE, ONE, Bitmap.Config.ARGB_8888
                ) // Single color bitmap will be created of 1x1 pixel
            } else {
                Bitmap.createBitmap(
                    drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888
                )
            }
        val canvas = Canvas(bitmap)
        drawable.setBounds(ZERO, ZERO, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    @ColorInt
    fun getDominantColorByUri(context: Context, imageUri: Uri): Int {
        return kotlin.runCatching {
            val bitmap: Bitmap = BitmapFactory.decodeFile(
                PathUtil.getPath(context, imageUri)
            )
            bitmap.getDominantColor()
        }.getOrDefault(Color.WHITE)
    }

    @ColorInt
    fun getDominantColorFromDrawable(imageDrawable: Drawable): Int {
        return kotlin.runCatching {
            val bitmap: Bitmap = imageDrawable.toBitmap() ?: return Color.WHITE
            bitmap.getDominantColor()
        }.getOrDefault(Color.WHITE)
    }

    @ColorInt
    fun Bitmap.getDominantColor(): Int {
        val newBitmap = Bitmap.createScaledBitmap(this, ONE, ONE, true)
        val color = newBitmap.getPixel(ZERO, ZERO)
        newBitmap.recycle()
        return color
    }

    @ColorInt
    fun Drawable.getAverageColor(): Int {
        return kotlin.runCatching {
            val bitmap = this.toBitmap() ?: return Color.WHITE
            val nCubeSize = 64
            val nBitmap = Bitmap.createScaledBitmap(bitmap, nCubeSize, nCubeSize, true)
            val pixels = IntArray(nCubeSize * nCubeSize)
            var rState = 0
            var gState = 0
            var bState = 0
            nBitmap.getPixels(pixels, 0, nCubeSize, 0, 0, nBitmap.width, nBitmap.height)
            for (y in 0 until 64) {
                for (x in 0 until 64) {
                    //цвет записан в DWORD 8 байт,рендж у цвета 0-255, это 2^8,это 2 байта; соответственно можно с оффсетом в 1 число записать все значения 4 каналов - argb, a - 24,r-16,g-8,b-0, это оффсеты
                    val currentColor = pixels[y * 64 + x]
                    rState += (currentColor shr 16) and 0xFF
                    gState += (currentColor shr 8) and 0xFF
                    bState += (currentColor) and 0xFF
                }
            }
            return Color.argb(255, rState / pixels.size, gState / pixels.size, bState / pixels.size)
        }.getOrDefault(Color.WHITE)
    }

    @ColorInt
    fun getAverageColorBtwWithFirstPreference(@ColorInt color1: Int, @ColorInt color2: Int): Int {
        return ColorUtils.blendARGB(color1, color2, .55F)
    }

    fun View.deleteFocus() {
        this.isEnabled = false
        this.isEnabled = true
    }

    fun RecyclerView.addItemDecorationDrawable(decoration: Int) {
        context?.let main@{ context ->
            DividerItemDecoration(context, DividerItemDecoration.VERTICAL).let {
                it.setDrawable(ContextCompat.getDrawable(context, decoration) ?: return@main)
                addItemDecoration(it)
            }
        }
    }

    fun ImageView.setDrawableStartLikeV2(like: Boolean, tvItemPostLikes: TextView) {
        @DrawableRes val drawableRes: Int
        @ColorRes val colorRes: Int

        if (like) {
            drawableRes = CoreR.drawable.ic_v2_like_checked_28x28
            colorRes = CoreR.color.redesign_post_outline_active
        } else {
            drawableRes = CoreR.drawable.ic_v2_like_unchecked_28x28
            colorRes = CoreR.color.redesign_post_outline_inactive
        }

        setImageDrawable(ContextCompat.getDrawable(context, drawableRes))
        imageTintList = ColorStateList.valueOf(resources.getColor(colorRes, null))

        val stateColor = ResourcesCompat.getColor(resources, colorRes, null)
        TextViewCompat.setCompoundDrawableTintList(
            tvItemPostLikes,
            ColorStateList.valueOf(stateColor)
        )
        tvItemPostLikes.setTextColor(stateColor)
    }


    fun ImageView.setImageDrawableSaveV2(save: Boolean) {
        val drawableRes = if (save) CoreR.drawable.ic_v2_bookmark_checked_28x28
        else CoreR.drawable.ic_v2_bookmark_unchecked_28x28

        setImageResource(drawableRes)
    }

    fun View.startAnimateAlphaInvis(duration: Long) {
        val animator = ValueAnimator.ofFloat(ONE_FLOAT, ZERO_FLOAT)
        animator.duration = duration
        animator.addUpdateListener { valueAnimator ->
            val animatedValue = valueAnimator.animatedValue as Float
            alpha = animatedValue
        }
        animator.start()
    }

    fun View.startAnimateAlphaVis(duration: Long, breakConditions: () -> Boolean = { false }) {
        val animator = ValueAnimator.ofFloat(ZERO_FLOAT, ONE_FLOAT)
        animator.duration = duration
        animator.addUpdateListener { valueAnimator ->
            val animatedValue = valueAnimator.animatedValue as Float

            if (animatedValue != ZERO_FLOAT && breakConditions()) animator.cancel()
            alpha = animatedValue
        }
        animator.start()
    }

    fun Context.sendSharePostIntent(usedId: String, itemId: String, shareType: ShareType) {
        val intent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(
                Intent.EXTRA_TEXT, when (shareType) {
                    ShareType.POST -> {
                        getString(
                            CoreR.string.share_intent_text_post, "$BASE_URL_POST$itemId"
                        )
                    }

                    ShareType.EVENT -> {
                        getString(
                            CoreR.string.share_intent_text_event, "$BASE_URL_EVENT$itemId"
                        )
                    }

                    ShareType.STORY -> {
                        getString(
                            CoreR.string.share_intent_text_story, "$BASE_URL_POST$itemId"
                        )
                    }

                    ShareType.USER -> {
                        getString(
                            CoreR.string.share_intent_text_user, "$BASE_URL$itemId"
                        )
                    }
                }
            )
            type = MIMETYPE_TEXT_PLAIN
        }

        if (intent.resolveActivity(packageManager) != null) {
            startActivity(
                Intent.createChooser(
                    intent, getString(CoreR.string.select_app)
                )
            )
        }
    }


    fun View.toBitmap(width: Int, height: Int): Bitmap {
        val b = Bitmap.createBitmap(
            width, height, Bitmap.Config.ARGB_8888
        )
        val c = Canvas(b)
        layout(left, top, right, bottom)
        draw(c)
        return b
    }

    @Deprecated("только для редакторов сторис")
    fun View.convertToBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(
            width, height, Bitmap.Config.ARGB_8888
        )
        layout(left, top, right, bottom)
        draw(Canvas(bitmap))

        val tvContainer = parent.parent as ViewGroup
        val matrix = Matrix()
        matrix.postRotate(tvContainer.rotation)
        matrix.postScale(tvContainer.scaleX, tvContainer.scaleY)
        return Bitmap.createBitmap(
            bitmap, ZERO, ZERO, bitmap.width, bitmap.height, matrix, true
        )
    }

    fun BottomSheetDialogFragment.disableBottomSheetDragging() {
        this.dialog?.let {
            val bottomSheet =
                it.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) as FrameLayout
            val behavior = BottomSheetBehavior.from(bottomSheet)
            behavior.isDraggable = false
        }
    }


    fun BottomSheetDialogFragment.expandDialogForFullHeight() {
        val bottomSheetDialog = dialog as BottomSheetDialog
        val parentLayout =
            bottomSheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        parentLayout?.let {
            val behaviour = BottomSheetBehavior.from(it)
            val layoutParams = it.layoutParams
            layoutParams.height = WindowManager.LayoutParams.MATCH_PARENT
            it.layoutParams = layoutParams
            behaviour.state = BottomSheetBehavior.STATE_EXPANDED
        }
    }
}